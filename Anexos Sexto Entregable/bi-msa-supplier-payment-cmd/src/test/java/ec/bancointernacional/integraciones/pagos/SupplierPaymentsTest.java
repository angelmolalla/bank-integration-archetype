package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_ok;DB_CLOSE_DELAY=-1",
        "payments.window.mode=OPEN", "payments.worker-delay-ms=50"
})
class SupplierPaymentsTest extends PaymentHttpTest {

    @Test
    void acceptsTheContractAndProcessesOneDebit() throws Exception {
        var response = post("pago-confirmado", order(150000));
        assertThat(response.statusCode()).isEqualTo(202);
        String paymentId = paymentId(response);
        assertThat(response.headers().firstValue("Location")).contains("/v1/payments/" + paymentId);
        assertThat(response.headers().firstValue("X-Correlation-Id")).contains("corr-prueba");

        awaitStatus(paymentId, "EJECUTADO");
        var replay = post("pago-confirmado", order(150000));
        assertThat(replay.statusCode()).isEqualTo(200);
        assertThat(paymentId(replay)).isEqualTo(paymentId);
        assertThat(debitCount(150000)).isEqualTo(1);

        var conflict = post("pago-confirmado", order(150001));
        assertThat(conflict.statusCode()).isEqualTo(409);
        assertThat(conflict.headers().firstValue("content-type").orElse("")).contains("application/problem+json");
        assertThat(body(conflict).path("code").asString()).isEqualTo("CLAVE_IDEMPOTENCIA_EN_USO");
        assertThat(body(conflict).path("correlationId").asString()).isEqualTo("corr-prueba");
        assertThat(debitCount(150001)).isZero();

        var other = send("/v1/payments/" + paymentId, "demo-otro-erp", null, null, null);
        assertThat(other.statusCode()).isEqualTo(404);
    }

    @Test
    void concurrentSubmissionsShareOnePaymentAndOneDebit() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var start = new CountDownLatch(1);
            var a = executor.submit(() -> { start.await(); return post("concurrente", order(180000)); });
            var b = executor.submit(() -> { start.await(); return post("concurrente", order(180000)); });
            start.countDown();

            var first = a.get(10, TimeUnit.SECONDS);
            var second = b.get(10, TimeUnit.SECONDS);
            assertThat(first.statusCode()).isIn(200, 202);
            assertThat(second.statusCode()).isEqualTo(first.statusCode() == 202 ? 200 : 202);
            assertThat(paymentId(second)).isEqualTo(paymentId(first));
            awaitStatus(paymentId(first), "EJECUTADO");
            assertThat(debitCount(180000)).isEqualTo(1);
        }
    }

    @Test
    void requiresADifferentApproverAboveTenThousandDollars() throws Exception {
        var created = post("requiere-firma", order(1_275_000));
        assertThat(created.statusCode()).isEqualTo(202);
        assertThat(body(created).path("status").asString()).isEqualTo("PENDIENTE_FIRMA");
        assertThat(debitCount(1_275_000)).isZero();
        String approval = "/demo/payments/" + paymentId(created) + "/approval";

        var samePerson = send(approval, "demo-creador-firmante", null, null, "{}");
        assertThat(samePerson.statusCode()).isEqualTo(403);
        var approved = send(approval, "demo-aprobador", null, null, "{}");
        assertThat(approved.statusCode()).isEqualTo(200);
        awaitStatus(paymentId(created), "EJECUTADO");
        assertThat(debitCount(1_275_000)).isEqualTo(1);
    }

    @Test
    void neverResendsAnExpiredReservationAfterAnInterruption() throws Exception {
        var registered = post("intento-interrumpido", order(1_275_001));
        assertThat(registered.statusCode()).isEqualTo(202);
        String id = paymentId(registered);
        jdbc.update("""
                UPDATE supplier_payment SET status = 'EN_PROCESO', attempt_deadline = CURRENT_TIMESTAMP
                WHERE payment_id = ?
                """, java.util.UUID.fromString(id));
        awaitStatus(id, "EN_VERIFICACION");
        var replay = post("intento-interrumpido", order(1_275_001));
        assertThat(paymentId(replay)).isEqualTo(id);
        assertThat(debitCount(1_275_001)).isZero();
    }

    @Test
    void rejectsInvalidInputWithAnErrorThatCanBeTraced() throws Exception {
        var invalid = post("monto-invalido", order(0));
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(body(invalid).path("code").asString()).isEqualTo("SOLICITUD_INVALIDA");
        assertThat(body(invalid).path("correlationId").asString()).isEqualTo("corr-prueba");

        var wrongId = send("/v1/payments/id-invalido", "demo-erp", null, null, null);
        assertThat(wrongId.statusCode()).isEqualTo(400);
        assertThat(wrongId.headers().firstValue("X-Correlation-Id")).hasValueSatisfying(id ->
                assertThat(body(wrongId).path("correlationId").asString()).isEqualTo(id));
        var unauthorized = send("/v1/payments", null, "sin-token", null, order(20000));
        assertThat(unauthorized.statusCode()).isEqualTo(401);
        assertThat(body(unauthorized).path("code").asString()).isEqualTo("TOKEN_INVALIDO");
        assertThat(unauthorized.headers().firstValue("WWW-Authenticate")).contains("Bearer");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void keepsTheExternalCorrelationInHttpAndUsesOnlyBankTraceForLogsAndStorage(CapturedOutput output)
            throws Exception {
        String external = "sensible-ficticio-0000000000";
        var created = send("/v1/payments", "demo-erp", "correlacion-privada", external, order(180101));
        assertThat(created.statusCode()).isEqualTo(202);
        String id = paymentId(created);
        assertThat(created.headers().firstValue("X-Correlation-Id")).contains(external);
        String trace = created.headers().firstValue("X-Bank-Trace-Id").orElseThrow();
        assertThat(trace).matches("bi:[0-9a-f-]{36}");
        assertThat(jdbc.queryForObject("SELECT correlation_id FROM supplier_payment WHERE payment_id = ?",
                String.class, UUID.fromString(id))).isEqualTo(trace);

        awaitStatus(id, "EJECUTADO");
        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> {
            var lines = output.getAll().lines().toList();
            assertThat(lines).anySatisfy(line -> assertThat(line)
                    .contains("bankTraceId=" + trace, "orden_registrada paymentId=" + id));
            assertThat(lines).anySatisfy(line -> assertThat(line)
                    .contains("bankTraceId=" + trace, "resultado_core paymentId=" + id));
        });

        var conflict = send("/v1/payments", "demo-erp", "correlacion-privada", external, order(180102));
        assertThat(conflict.statusCode()).isEqualTo(409);
        assertThat(conflict.headers().firstValue("X-Correlation-Id")).contains(external);
        assertThat(conflict.headers().firstValue("X-Bank-Trace-Id")).hasValueSatisfying(
                supportTrace -> assertThat(supportTrace).isNotEqualTo(trace).startsWith("bi:"));
        assertThat(body(conflict).path("correlationId").asString()).isEqualTo(external);
        assertThat(output.getAll()).doesNotContain(external);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void doesNotLogAnExternalCorrelationPersistedByThePreviousVersion(CapturedOutput output) throws Exception {
        var created = post("correlacion-historica", order(1_275_002));
        assertThat(created.statusCode()).isEqualTo(202);
        assertThat(body(created).path("status").asString()).isEqualTo("PENDIENTE_FIRMA");
        String id = paymentId(created);
        String oldCorrelation = "correlacion-historica-ficticia-0000000000";
        assertThat(jdbc.update("UPDATE supplier_payment SET correlation_id = ? WHERE payment_id = ?",
                oldCorrelation, UUID.fromString(id))).isEqualTo(1);

        var approved = send("/demo/payments/" + id + "/approval", "demo-aprobador", null, null, "{}");
        assertThat(approved.statusCode()).isEqualTo(200);
        awaitStatus(id, "EJECUTADO");
        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> assertThat(output.getAll().lines().toList())
                .anySatisfy(line -> assertThat(line)
                        .contains("bankTraceId=bi:" + id, "resultado_core paymentId=" + id)));
        assertThat(output.getAll()).doesNotContain(oldCorrelation);
        assertThat(debitCount(1_275_002)).isEqualTo(1);
    }

    @Test
    void swaggerUsesTheUnmodifiedContractFromDeliverableFive() throws Exception {
        var swagger = send("/swagger-ui/index.html", null, null, null, null);
        assertThat(swagger.statusCode()).isEqualTo(200);
        assertThat(swagger.body()).contains("Swagger UI");

        var config = send("/internal/openapi-runtime/swagger-config", null, null, null, null);
        assertThat(config.statusCode()).isEqualTo(200);
        assertThat(body(config).path("url").asString()).isEqualTo("/contracts/openapi-pagos.yaml");
        assertThat(body(config).path("supportedSubmitMethods").size()).isZero();

        var contract = send("/contracts/openapi-pagos.yaml", null, null, null, null);
        assertThat(contract.statusCode()).isEqualTo(200);
        assertThat(contract.body()).isEqualTo(Files.readString(Path.of("contracts", "openapi-pagos.yaml")));
    }
}
