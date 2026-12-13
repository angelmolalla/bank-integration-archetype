package ec.bancointernacional.integraciones.pagos.service;

import ec.bancointernacional.integraciones.pagos.domain.Payment.Owner;

public interface AccessService {
    Actor actor(String authorization, Role required);
    boolean permits(Owner owner, String sourceAccount);

    record Actor(Owner owner, String person, Role role) {}

    enum Role { ERP, READ, APPROVER, OPERATOR }
}
