package ec.bancointernacional.integraciones.pagos.service.impl;

import static ec.bancointernacional.integraciones.pagos.exception.PaymentException.Kind.*;
import static ec.bancointernacional.integraciones.pagos.domain.Payment.State.*;

import ec.bancointernacional.integraciones.pagos.dao.PaymentDao;
import ec.bancointernacional.integraciones.pagos.exception.PaymentException;
import ec.bancointernacional.integraciones.pagos.service.AccessService;
import ec.bancointernacional.integraciones.pagos.service.AccessService.Actor;
import ec.bancointernacional.integraciones.pagos.service.PaymentService;
import ec.bancointernacional.integraciones.pagos.domain.CoreWindow;
import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Instruction;
import ec.bancointernacional.integraciones.pagos.domain.Payment.State;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private final PaymentDao store;
    private final AccessService access;
    private final CoreWindow window;
    private final Clock clock;
    private final boolean deferEnabled;

    public PaymentServiceImpl(PaymentDao store, AccessService access, CoreWindow window, Clock clock,
                          @Value("${payments.window.defer-enabled}") boolean deferEnabled) {
        this.store = store;
        this.access = access;
        this.window = window;
        this.clock = clock;
        this.deferEnabled = deferEnabled;
    }

    @Override
    public Registration create(Actor actor, String key, Instruction order, String correlationId) {
        requireAccount(actor, order);
        var existing = store.findByKey(actor.owner(), key);
        if (existing.isPresent()) {
            return replay(existing.get(), order);
        }

        Instant now = clock.instant();
        State initial = order.requiresSeparateApprover() ? PENDIENTE_FIRMA : readyState(now);
        Instant opening = initial == EN_ESPERA_DE_VENTANA ? window.nextOpening(now) : null;
        var payment = new Payment(UUID.randomUUID(), actor.owner(), actor.person(), order, initial, now, now,
                opening, correlationId);
        try {
            store.insert(payment, key);
        } catch (DuplicateKeyException race) {
            // La restricción en la base arbitra los POST simultáneos.
            return store.findByKey(actor.owner(), key).map(p -> replay(p, order))
                    .orElseThrow(() -> new PaymentException(SERVICIO_NO_DISPONIBLE));
        }
        log.info("orden_registrada paymentId={} estado={}", payment.id(), initial);
        return new Registration(payment, true);
    }

    @Override
    public Payment read(Actor actor, UUID id) {
        var payment = store.find(id).filter(p -> p.owner().equals(actor.owner()))
                .orElseThrow(() -> new PaymentException(RECURSO_NO_ENCONTRADO));
        requireAccount(actor, payment.instruction());
        return payment;
    }

    @Override
    public Payment approve(Actor actor, UUID id) {
        var payment = read(actor, id);
        if (payment.creator().equals(actor.person())) {
            throw new PaymentException(PERMISO_INSUFICIENTE);
        }
        if (payment.state() != PENDIENTE_FIRMA) {
            throw new PaymentException(ESTADO_INCOMPATIBLE);
        }
        Instant now = clock.instant();
        State target = readyState(now);
        Instant opening = target == EN_ESPERA_DE_VENTANA ? window.nextOpening(now) : null;
        if (!store.approve(id, actor.person(), target, now, opening)) {
            throw new PaymentException(ESTADO_INCOMPATIBLE);
        }
        log.info("firma_validada paymentId={}", id);
        return store.find(id).orElseThrow();
    }

    @Override
    public Payment forInvestigation(UUID id) {
        return store.find(id).orElseThrow(() -> new PaymentException(RECURSO_NO_ENCONTRADO));
    }

    @Override
    public Payment recordResolution(UUID id, State result, UUID receipt, String evidence) {
        try {
            if (!store.finish(id, EN_VERIFICACION, result, clock.instant(), receipt, evidence)) {
                throw new PaymentException(ESTADO_INCOMPATIBLE);
            }
        } catch (DuplicateKeyException alreadyUsed) {
            throw new PaymentException(EVIDENCIA_YA_ASOCIADA);
        }
        log.info("verificacion_resuelta paymentId={} estado={}", id, result);
        return store.find(id).orElseThrow();
    }

    private State readyState(Instant now) {
        if (window.isOpen(now)) {
            return LISTO_PARA_ENVIO;
        }
        if (deferEnabled) {
            return EN_ESPERA_DE_VENTANA;
        }
        long seconds = Duration.between(now, window.nextOpening(now)).toSeconds() + 1;
        throw new PaymentException(VENTANA_CORE_CERRADA, Math.toIntExact(seconds));
    }

    private void requireAccount(Actor actor, Instruction order) {
        if (!access.permits(actor.owner(), order.sourceAccountId())) {
            throw new PaymentException(PERMISO_INSUFICIENTE);
        }
    }

    private Registration replay(Payment existing, Instruction request) {
        if (!existing.instruction().equals(request)) {
            throw new PaymentException(CLAVE_IDEMPOTENCIA_EN_USO);
        }
        log.info("orden_recuperada paymentId={} estado={}", existing.id(), existing.state());
        return new Registration(existing, false);
    }

}
