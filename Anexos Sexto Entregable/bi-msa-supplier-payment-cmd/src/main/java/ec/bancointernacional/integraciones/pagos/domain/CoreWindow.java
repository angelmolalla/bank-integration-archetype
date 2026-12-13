package ec.bancointernacional.integraciones.pagos.domain;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CoreWindow {

    private static final ZoneId ZONE = ZoneId.of("America/Guayaquil");
    private static final LocalTime CLOSES = LocalTime.of(23, 0);
    private static final LocalTime OPENS = LocalTime.of(1, 30);
    private final Mode mode;

    public CoreWindow(@Value("${payments.window.mode}") Mode mode) {
        this.mode = mode;
    }

    public boolean isOpen(Instant time) {
        LocalTime local = time.atZone(ZONE).toLocalTime();
        return switch (mode) {
            case OPEN -> true;
            case CLOSED -> false;
            case LIVE -> !local.isBefore(OPENS) && local.isBefore(CLOSES);
        };
    }

    public Instant nextOpening(Instant time) {
        var local = time.atZone(ZONE);
        var date = local.toLocalDate();
        if (!local.toLocalTime().isBefore(OPENS)) {
            date = date.plusDays(1);
        }
        return date.atTime(OPENS).atZone(ZONE).toInstant();
    }

    public enum Mode { LIVE, OPEN, CLOSED }
}
