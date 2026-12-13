package ec.bancointernacional.integraciones.pagos.dao;

import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Owner;
import ec.bancointernacional.integraciones.pagos.domain.Payment.State;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PaymentDao {
    void insert(Payment payment, String key);
    Optional<Payment> findByKey(Owner owner, String key);
    Optional<Payment> find(UUID id);
    Optional<Payment> next(Instant now);
    boolean approve(UUID id, String approver, State target, Instant now, Instant opening);
    boolean claim(Payment payment, Instant now, Instant deadline);
    void waitForWindow(UUID id, State from, Instant now, Instant opening);
    boolean finish(UUID id, State from, State target, Instant now, UUID receipt, String evidence);
    int recoverUncertainAttempts(Instant now);
}
