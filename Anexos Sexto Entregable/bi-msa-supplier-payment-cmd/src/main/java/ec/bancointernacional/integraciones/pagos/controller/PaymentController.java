package ec.bancointernacional.integraciones.pagos.controller;

import static ec.bancointernacional.integraciones.pagos.service.AccessService.Role.ERP;
import static ec.bancointernacional.integraciones.pagos.service.AccessService.Role.READ;

import ec.bancointernacional.integraciones.pagos.config.BankTraceId;
import ec.bancointernacional.integraciones.pagos.config.CorrelationFilter;
import ec.bancointernacional.integraciones.pagos.dto.CreatePaymentRequest;
import ec.bancointernacional.integraciones.pagos.dto.PaymentStatusResponse;
import ec.bancointernacional.integraciones.pagos.service.AccessService;
import ec.bancointernacional.integraciones.pagos.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/v1/payments", produces = MediaType.APPLICATION_JSON_VALUE)
public class PaymentController {

    private final PaymentService service;
    private final AccessService access;

    public PaymentController(PaymentService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PaymentStatusResponse> create(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token,
            @RequestHeader("Idempotency-Key") @Pattern(regexp = "^[A-Za-z0-9._:-]{1,128}$") String key,
            @RequestHeader(name = CorrelationFilter.HEADER, required = false)
            @Pattern(regexp = "^[A-Za-z0-9._-]{1,128}$") String requestCorrelation,
            @RequestAttribute(BankTraceId.ATTRIBUTE) String bankTraceId,
            @Valid @RequestBody CreatePaymentRequest request) {
        var registration = service.create(access.actor(token, ERP), key, request.toInstruction(), bankTraceId);
        var payment = registration.payment();
        var status = registration.created() ? HttpStatus.ACCEPTED : HttpStatus.OK;
        return ResponseEntity.status(status).location(URI.create("/v1/payments/" + payment.id()))
                .body(PaymentStatusResponse.from(payment));
    }

    @GetMapping("/{paymentId}")
    public PaymentStatusResponse status(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token,
            @RequestHeader(name = CorrelationFilter.HEADER, required = false)
            @Pattern(regexp = "^[A-Za-z0-9._-]{1,128}$") String requestCorrelation,
            @PathVariable UUID paymentId) {
        return PaymentStatusResponse.from(service.read(access.actor(token, READ), paymentId));
    }
}
