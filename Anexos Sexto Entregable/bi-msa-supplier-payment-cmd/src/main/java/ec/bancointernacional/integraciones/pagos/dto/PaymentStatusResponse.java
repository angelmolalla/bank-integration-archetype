package ec.bancointernacional.integraciones.pagos.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import ec.bancointernacional.integraciones.pagos.domain.Payment;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentStatusResponse(UUID paymentId, Payment.State status, Instant createdAt,
                                    Instant updatedAt, Instant earliestExecutionAt) {

    public static PaymentStatusResponse from(Payment payment) {
        return new PaymentStatusResponse(payment.id(), payment.state(), payment.createdAt(), payment.updatedAt(),
                payment.earliestExecutionAt());
    }
}
