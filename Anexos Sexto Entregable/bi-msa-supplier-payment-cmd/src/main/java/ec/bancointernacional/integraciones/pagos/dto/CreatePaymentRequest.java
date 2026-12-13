package ec.bancointernacional.integraciones.pagos.dto;

import static ec.bancointernacional.integraciones.pagos.exception.PaymentException.Kind.SOLICITUD_INVALIDA;

import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.exception.PaymentException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotNull @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$") String sourceAccountId,
        @Valid @NotNull Destination destination,
        @Valid @NotNull Amount amount,
        @Size(min = 1, max = 64) String reference) {

    public Payment.Instruction toInstruction() {
        if ((destination.type() == Payment.Destination.INTERBANCARIA) != (destination.bankCode() != null)) {
            throw new PaymentException(SOLICITUD_INVALIDA);
        }
        return new Payment.Instruction(sourceAccountId, destination.type(), destination.accountNumber(),
                destination.bankCode(), amount.amountMinor(), amount.currency(), reference);
    }

    public record Destination(
            @NotNull Payment.Destination type,
            @NotNull @Pattern(regexp = "^[0-9]{1,34}$") String accountNumber,
            @Size(min = 1, max = 20) String bankCode) {}

    public record Amount(
            @NotNull @Min(1) @Max(9_007_199_254_740_991L) Long amountMinor,
            @NotNull @Pattern(regexp = "^USD$") String currency) {}
}
