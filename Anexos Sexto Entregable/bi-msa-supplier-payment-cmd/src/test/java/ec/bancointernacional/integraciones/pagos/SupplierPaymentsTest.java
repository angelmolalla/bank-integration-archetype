package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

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
