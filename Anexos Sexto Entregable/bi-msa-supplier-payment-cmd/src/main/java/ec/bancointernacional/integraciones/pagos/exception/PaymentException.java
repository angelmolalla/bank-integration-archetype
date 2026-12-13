package ec.bancointernacional.integraciones.pagos.exception;

public class PaymentException extends RuntimeException {

    private final Kind kind;
    private final Integer retryAfter;

    public PaymentException(Kind kind) {
        this(kind, null);
    }

    public PaymentException(Kind kind, Integer retryAfter) {
        super(kind.name());
        this.kind = kind;
        this.retryAfter = retryAfter;
    }

    public Kind kind() {
        return kind;
    }

    public Integer retryAfter() {
        return retryAfter;
    }

    public enum Kind {
        SOLICITUD_INVALIDA, TOKEN_INVALIDO, PERMISO_INSUFICIENTE, RECURSO_NO_ENCONTRADO,
        CLAVE_IDEMPOTENCIA_EN_USO, PAGO_NO_ADMITIDO, VENTANA_CORE_CERRADA,
        SERVICIO_NO_DISPONIBLE, ESTADO_INCOMPATIBLE, EVIDENCIA_YA_ASOCIADA, ERROR_INTERNO
    }
}
