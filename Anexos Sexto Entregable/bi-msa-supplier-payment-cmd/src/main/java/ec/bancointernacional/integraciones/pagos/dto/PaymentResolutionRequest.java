package ec.bancointernacional.integraciones.pagos.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record PaymentResolutionRequest(@NotNull Outcome outcome, UUID receipt,
                                       @NotNull @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String evidenceId) {
    public enum Outcome { EJECUTADO, RECHAZADO }
}
