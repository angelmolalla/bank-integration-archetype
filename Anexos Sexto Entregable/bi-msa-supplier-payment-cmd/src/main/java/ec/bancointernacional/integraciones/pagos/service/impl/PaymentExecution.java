package ec.bancointernacional.integraciones.pagos.service.impl;

import static ec.bancointernacional.integraciones.pagos.domain.Payment.State.*;

import ec.bancointernacional.integraciones.pagos.config.BankTraceId;
import ec.bancointernacional.integraciones.pagos.dao.PaymentDao;
import ec.bancointernacional.integraciones.pagos.service.AccessService;
import ec.bancointernacional.integraciones.pagos.domain.CoreWindow;
import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.domain.TransferGateway;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class PaymentExecution {

    private static final Logger log = LoggerFactory.getLogger(PaymentExecution.class);
    private final PaymentDao store;
    private final TransferGateway core;
    private final AccessService access;
    private final CoreWindow window;
    private final Clock clock;
    private final Duration attemptLifetime;

    public PaymentExecution(PaymentDao store, TransferGateway core, AccessService access, CoreWindow window,
                            Clock clock, @Value("${payments.core-timeout}") Duration coreTimeout) {
        this.store = store;
        this.core = core;
        this.access = access;
        this.window = window;
        this.clock = clock;
        this.attemptLifetime = coreTimeout.plusSeconds(15);
    }

    @Scheduled(fixedDelayString = "${payments.worker-delay-ms}")
    public void processNext() {
        try {
            Instant now = clock.instant();
            int recovered = store.recoverUncertainAttempts(now);
            if (recovered > 0) {
                log.warn("intentos_vencidos_en_verificacion cantidad={}", recovered);
            }
            store.next(now).ifPresent(this::dispatch);
        } catch (RuntimeException failure) {
            log.error("ejecucion_interrumpida tipo={}", failure.getClass().getSimpleName());
        }
    }

    private void dispatch(Payment payment) {
        String traceId = BankTraceId.forPayment(payment.storedTraceId(), payment.id());
        try (var ignored = MDC.putCloseable(BankTraceId.MDC_KEY, traceId)) {
            Instant now = clock.instant();
            if (!window.isOpen(now)) {
                store.waitForWindow(payment.id(), payment.state(), now, window.nextOpening(now));
                return;
            }
            if (!access.permits(payment.owner(), payment.instruction().sourceAccountId())) {
                store.finish(payment.id(), payment.state(), RECHAZADO, now, null, "ACCESO_REVOCADO");
                return;
            }

            // La reserva se confirma antes de cualquier llamada al Core.
            if (!store.claim(payment, now, now.plus(attemptLifetime))) {
                return;
            }
            Instant beforeCall = clock.instant();
            if (!window.isOpen(beforeCall)) {
                store.waitForWindow(payment.id(), EN_PROCESO, beforeCall, window.nextOpening(beforeCall));
                return;
            }

            var result = core.transfer(payment.instruction());
            var status = result.receipt() == null ? EN_VERIFICACION : EJECUTADO;
            if (store.finish(payment.id(), EN_PROCESO, status, clock.instant(), result.receipt(), null)) {
                log.info("resultado_core paymentId={} estado={} causa={}", payment.id(), status, result.reason());
            }
        }
    }
}
