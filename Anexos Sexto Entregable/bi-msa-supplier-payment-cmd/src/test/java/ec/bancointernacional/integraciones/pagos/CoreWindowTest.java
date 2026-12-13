package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;

import ec.bancointernacional.integraciones.pagos.domain.CoreWindow;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class CoreWindowTest {

    @Test
    void usesBankLocalTimeAcrossMidnight() {
        var window = new CoreWindow(CoreWindow.Mode.LIVE);
        var lastBeforeClosure = Instant.parse("2026-12-14T03:59:59Z");
        var closes = Instant.parse("2026-12-14T04:00:00Z");
        var opens = Instant.parse("2026-12-14T06:30:00Z");
        assertThat(window.isOpen(lastBeforeClosure)).isTrue();
        assertThat(window.isOpen(closes)).isFalse();
        assertThat(window.isOpen(opens.minusSeconds(1))).isFalse();
        assertThat(window.isOpen(opens)).isTrue();
        assertThat(window.nextOpening(closes)).isEqualTo(opens);
        assertThat(window.nextOpening(opens.minusSeconds(1))).isEqualTo(opens);
    }
}
