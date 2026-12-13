package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_closed;DB_CLOSE_DELAY=-1",
        "payments.window.mode=CLOSED", "payments.window.defer-enabled=false", "payments.worker-delay-ms=50"
})
class ClosedCoreTest extends PaymentHttpTest {

    @Test
    void rejectsNewReadyPaymentDuringClosureBeforeRecordingIt() throws Exception {
        var closed = post("cierre", order(310000));
        assertThat(closed.statusCode()).isEqualTo(503);
        assertThat(body(closed).path("code").asString()).isEqualTo("VENTANA_CORE_CERRADA");
        assertThat(closed.headers().firstValue("Retry-After")).isPresent();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM supplier_payment", Integer.class)).isZero();
        assertThat(debitCount(310000)).isZero();
    }
}
