package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:core_error_99;DB_CLOSE_DELAY=-1",
        "payments.simulator.mode=ERROR_99", "payments.window.mode=OPEN", "payments.worker-delay-ms=50"
})
class CoreError99Test extends PaymentHttpTest {

    @Test
    void preservesAnUncertainResultWhenTheCoreReturnsItsGenericError() throws Exception {
        var initial = post("error-99", order(220099));
        assertThat(initial.statusCode()).isEqualTo(202);
        awaitStatus(paymentId(initial), "EN_VERIFICACION");
        var replay = post("error-99", order(220099));
        assertThat(paymentId(replay)).isEqualTo(paymentId(initial));
        assertThat(body(replay).path("status").asString()).isEqualTo("EN_VERIFICACION");
        assertThat(debitCount(220099)).isZero();
    }
}
