package ec.bancointernacional.integraciones.pagos.service;

import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Instruction;
import ec.bancointernacional.integraciones.pagos.domain.Payment.State;
import ec.bancointernacional.integraciones.pagos.service.AccessService.Actor;
import java.util.UUID;

public interface PaymentService {
    Registration create(Actor actor, String key, Instruction order, String correlationId);
    Payment read(Actor actor, UUID id);
    Payment approve(Actor actor, UUID id);
    Payment forInvestigation(UUID id);
    Payment recordResolution(UUID id, State result, UUID receipt, String evidence);

    record Registration(Payment payment, boolean created) {}
}
