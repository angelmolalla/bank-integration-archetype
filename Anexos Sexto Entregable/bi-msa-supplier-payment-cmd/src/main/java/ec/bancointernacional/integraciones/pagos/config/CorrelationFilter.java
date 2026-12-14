package ec.bancointernacional.integraciones.pagos.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class CorrelationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String RESPONSE_CORRELATION_ATTRIBUTE = "responseCorrelationId";
    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9._-]{1,128}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String supplied = request.getHeader(HEADER);
        UUID requestId = UUID.randomUUID();
        String traceId = BankTraceId.from(requestId);
        String responseId = supplied != null && VALID.matcher(supplied).matches() ? supplied : requestId.toString();
        request.setAttribute(RESPONSE_CORRELATION_ATTRIBUTE, responseId);
        request.setAttribute(BankTraceId.ATTRIBUTE, traceId);
        response.setHeader(HEADER, responseId);
        response.setHeader(BankTraceId.HEADER, traceId);
        response.setHeader("Cache-Control", "no-store");
        try (var ignored = MDC.putCloseable(BankTraceId.MDC_KEY, traceId)) {
            chain.doFilter(request, response);
        }
    }
}
