package ec.bancointernacional.integraciones.pagos.controller;

import static ec.bancointernacional.integraciones.pagos.domain.Payment.State.*;
import static ec.bancointernacional.integraciones.pagos.exception.PaymentException.Kind.*;
import static ec.bancointernacional.integraciones.pagos.service.AccessService.Role.APPROVER;
import static ec.bancointernacional.integraciones.pagos.service.AccessService.Role.OPERATOR;

import ec.bancointernacional.integraciones.pagos.adapter.soap.WsTransferenciaSimulator;
import ec.bancointernacional.integraciones.pagos.dto.PaymentResolutionRequest;
import ec.bancointernacional.integraciones.pagos.dto.PaymentStatusResponse;
import ec.bancointernacional.integraciones.pagos.exception.PaymentException;
import ec.bancointernacional.integraciones.pagos.service.AccessService;
import ec.bancointernacional.integraciones.pagos.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/demo")
@ConditionalOnProperty(name = "payments.demo-enabled", havingValue = "true", matchIfMissing = true)
public class DemoOperationsController {

    private final AccessService access;
    private final PaymentService payments;
    private final WsTransferenciaSimulator simulator;

    public DemoOperationsController(AccessService access, PaymentService payments, WsTransferenciaSimulator simulator) {
        this.access = access;
        this.payments = payments;
        this.simulator = simulator;
    }

    @PostMapping("/payments/{paymentId}/approval")
    public PaymentStatusResponse approve(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token,
            @PathVariable UUID paymentId) {
        return PaymentStatusResponse.from(payments.approve(access.actor(token, APPROVER), paymentId));
    }

    @GetMapping("/core/debits")
    public List<WsTransferenciaSimulator.DebitEvidence> listDebits(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token,
            @RequestParam @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$") String account,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        access.actor(token, OPERATOR);
        return simulator.findDebits(account, date);
    }

    @PostMapping("/payments/{paymentId}/resolution")
    public PaymentStatusResponse resolve(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token,
            @PathVariable UUID paymentId, @Valid @RequestBody PaymentResolutionRequest resolution) {
        access.actor(token, OPERATOR);
        var payment = payments.forInvestigation(paymentId);
        if (payment.state() != EN_VERIFICACION) {
            throw new PaymentException(ESTADO_INCOMPATIBLE);
        }
        if (resolution.outcome() == PaymentResolutionRequest.Outcome.EJECUTADO) {
            if (resolution.receipt() == null || !simulator.matches(
                    resolution.receipt(), payment.instruction(), payment.createdAt())) {
                throw new PaymentException(PAGO_NO_ADMITIDO);
            }
            return PaymentStatusResponse.from(
                    payments.recordResolution(paymentId, EJECUTADO, resolution.receipt(), resolution.evidenceId()));
        }
        if (resolution.receipt() != null) {
            throw new PaymentException(SOLICITUD_INVALIDA);
        }
        return PaymentStatusResponse.from(
                payments.recordResolution(paymentId, RECHAZADO, null, resolution.evidenceId()));
    }
}
