package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_body_timeout;DB_CLOSE_DELAY=-1",
        "payments.simulator.mode=TIMEOUT_DURING_BODY", "payments.core-timeout=1500ms",
        "payments.window.mode=OPEN", "payments.worker-delay-ms=50"
})
@ExtendWith(OutputCaptureExtension.class)
class PaymentBodyTimeoutTest extends PaymentHttpTest {

    @Test
    void timesOutAfterTheCoreStartsItsResponseAndDoesNotDebitAgain(CapturedOutput output) throws Exception {
        String order = order(225000);
        var initial = post("respuesta-parcial", order);
        assertThat(initial.statusCode()).isEqualTo(202);
        String id = paymentId(initial);

        awaitStatus(id, "EN_VERIFICACION");
        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> assertThat(output.getAll())
                .contains("resultado_core paymentId=" + id + " estado=EN_VERIFICACION causa=TIMEOUT"));

        var repeated = post("respuesta-parcial", order);
        assertThat(repeated.statusCode()).isEqualTo(200);
        assertThat(paymentId(repeated)).isEqualTo(id);
        assertThat(body(repeated).path("status").asString()).isEqualTo("EN_VERIFICACION");
        assertThat(debitCount(225000)).isEqualTo(1);
    }
}
