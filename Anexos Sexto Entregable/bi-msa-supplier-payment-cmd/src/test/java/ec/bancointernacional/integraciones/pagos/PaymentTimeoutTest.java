package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_timeout;DB_CLOSE_DELAY=-1",
        "payments.simulator.mode=TIMEOUT_AFTER_DEBIT", "payments.core-timeout=1500ms",
        "payments.window.mode=OPEN", "payments.worker-delay-ms=50"
})
class PaymentTimeoutTest extends PaymentHttpTest {

    @Test
    void distinguishesTimeoutAfterDebitFromARejectionAndNeverResends() throws Exception {
        String order = order(220000);
        var initial = post("pago-timeout", order);
        assertThat(initial.statusCode()).isEqualTo(202);
        String id = paymentId(initial);

        awaitStatus(id, "EN_VERIFICACION");
        assertThat(debitCount(220000)).isEqualTo(1);
        var repeated = post("pago-timeout", order);
        assertThat(repeated.statusCode()).isEqualTo(200);
        assertThat(paymentId(repeated)).isEqualTo(id);
        assertThat(body(repeated).path("status").asString()).isEqualTo("EN_VERIFICACION");

        var date = LocalDate.now(ZoneId.of("America/Guayaquil"));
        var ledger = send("/demo/core/debits?account=cta_demo_01&date=" + date,
                "demo-operador", null, null, null);
        assertThat(ledger.statusCode()).isEqualTo(200);
        assertThat(body(ledger).size()).isEqualTo(1);
        String receipt = body(ledger).get(0).path("receipt").asString();
        var resolution = send("/demo/payments/" + id + "/resolution", "demo-operador", null, null,
                """
                {"outcome":"EJECUTADO","receipt":"%s","evidenceId":"CASO-PRUEBA-01"}
                """.formatted(receipt));

        assertThat(resolution.statusCode()).isEqualTo(200);
        awaitStatus(id, "EJECUTADO");
        assertThat(debitCount(220000)).isEqualTo(1);
    }
}
