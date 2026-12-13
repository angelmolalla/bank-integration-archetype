package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_deferred;DB_CLOSE_DELAY=-1",
        "payments.window.defer-enabled=true", "payments.worker-delay-ms=50"
})
@Import(DeferredPaymentTest.TimeControl.class)
class DeferredPaymentTest extends PaymentHttpTest {

    private static final Instant OPENING = Instant.parse("2026-12-14T06:30:00Z");
    private static final AtomicReference<Instant> NOW = new AtomicReference<>(OPENING.minusSeconds(60));

    @Test
    void queuesDuringClosureAndDispatchesOnceAfterReopening() throws Exception {
        var deferred = post("diferido", order(310001));
        assertThat(deferred.statusCode()).isEqualTo(202);
        assertThat(body(deferred).path("status").asString()).isEqualTo("EN_ESPERA_DE_VENTANA");
        assertThat(Instant.parse(body(deferred).path("earliestExecutionAt").asString())).isEqualTo(OPENING);
        assertThat(debitCount(310001)).isZero();

        NOW.set(OPENING);
        awaitStatus(paymentId(deferred), "EJECUTADO");
        assertThat(debitCount(310001)).isEqualTo(1);
    }

    @TestConfiguration
    static class TimeControl {
        @Bean
        @Primary
        Clock testClock() {
            return new Clock() {
                @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
                @Override public Clock withZone(java.time.ZoneId zone) { return Clock.fixed(instant(), zone); }
                @Override public Instant instant() { return NOW.get(); }
            };
        }
    }
}
