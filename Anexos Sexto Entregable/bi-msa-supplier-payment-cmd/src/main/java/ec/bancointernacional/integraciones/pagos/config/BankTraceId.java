package ec.bancointernacional.integraciones.pagos.config;

import java.util.UUID;
import java.util.regex.Pattern;

public final class BankTraceId {

    public static final String HEADER = "X-Bank-Trace-Id";
    public static final String ATTRIBUTE = "bankTraceId";
    public static final String MDC_KEY = "bankTraceId";

    // El prefijo contiene un carácter que el contrato nunca ha aceptado del ERP.
    private static final String PREFIX = "bi:";
    private static final Pattern STORED_FORMAT = Pattern.compile(
            PREFIX + "[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}");

    private BankTraceId() {}

    public static String from(UUID id) {
        return PREFIX + id;
    }

    public static String forPayment(String storedValue, UUID paymentId) {
        return storedValue != null && STORED_FORMAT.matcher(storedValue).matches()
                ? storedValue : from(paymentId);
    }
}
