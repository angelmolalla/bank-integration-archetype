package ec.bancointernacional.integraciones.pagos.service.impl;

import static ec.bancointernacional.integraciones.pagos.exception.PaymentException.Kind.*;

import ec.bancointernacional.integraciones.pagos.exception.PaymentException;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Owner;
import ec.bancointernacional.integraciones.pagos.service.AccessService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Identidades y consentimientos ficticios para ejecutar la demo en local. */
@Component
@ConditionalOnProperty(name = "payments.demo-enabled", havingValue = "true", matchIfMissing = true)
public class DemoAccessService implements AccessService {

    private static final Owner CONTANUBE = new Owner("contanube", "empresa-demo-01");
    private static final Owner OTHER = new Owner("contanube", "empresa-demo-02");

    @Override
    public Actor actor(String authorization, Role required) {
        if (authorization == null) {
            throw new PaymentException(TOKEN_INVALIDO);
        }
        Actor actor = switch (authorization) {
            case "Bearer demo-erp" -> new Actor(CONTANUBE, "creador-demo", Role.ERP);
            case "Bearer demo-erp-lectura" -> new Actor(CONTANUBE, "lector-demo", Role.READ);
            case "Bearer demo-otro-erp" -> new Actor(OTHER, "creador-otro", Role.ERP);
            case "Bearer demo-aprobador" -> new Actor(CONTANUBE, "aprobador-demo", Role.APPROVER);
            case "Bearer demo-creador-firmante" -> new Actor(CONTANUBE, "creador-demo", Role.APPROVER);
            case "Bearer demo-operador" -> new Actor(null, "operador-demo", Role.OPERATOR);
            default -> throw new PaymentException(TOKEN_INVALIDO);
        };
        if (actor.role() != required && !(required == Role.READ && actor.role() == Role.ERP)) {
            throw new PaymentException(PERMISO_INSUFICIENTE);
        }
        return actor;
    }

    @Override
    public boolean permits(Owner owner, String sourceAccount) {
        return (CONTANUBE.equals(owner) && "cta_demo_01".equals(sourceAccount))
                || (OTHER.equals(owner) && "cta_demo_02".equals(sourceAccount));
    }

}
