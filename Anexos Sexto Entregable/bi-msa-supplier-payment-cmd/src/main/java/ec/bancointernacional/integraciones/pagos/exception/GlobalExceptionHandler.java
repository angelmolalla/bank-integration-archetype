package ec.bancointernacional.integraciones.pagos.exception;

import ec.bancointernacional.integraciones.pagos.config.CorrelationFilter;
import ec.bancointernacional.integraciones.pagos.exception.PaymentException.Kind;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(PaymentException.class)
    ResponseEntity<ProblemDetail> handlePayment(PaymentException error, HttpServletRequest request) {
        return paymentProblem(error.kind(), error.retryAfter(), request);
    }

    @ExceptionHandler({TransientDataAccessException.class, CannotGetJdbcConnectionException.class})
    ResponseEntity<ProblemDetail> handleUnavailable(Exception error, HttpServletRequest request) {
        log.warn("dependencia_no_disponible tipo={}", error.getClass().getSimpleName());
        return paymentProblem(Kind.SERVICIO_NO_DISPONIBLE, null, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleRequest(Exception error, HttpServletRequest request) {
        if (error instanceof ErrorResponse webError && webError.getStatusCode().is4xxClientError()) {
            if (webError.getStatusCode().value() == 404) {
                return paymentProblem(Kind.RECURSO_NO_ENCONTRADO, null, request);
            }
            return problem(webError.getStatusCode(), Kind.SOLICITUD_INVALIDA, "Solicitud inválida",
                    "Revise el formato y el método de la solicitud.", webError.getHeaders(), request);
        }
        if (error instanceof HttpMessageNotReadableException || error instanceof MethodArgumentTypeMismatchException) {
            return paymentProblem(Kind.SOLICITUD_INVALIDA, null, request);
        }
        log.error("error_interno tipo={}", error.getClass().getSimpleName());
        return paymentProblem(Kind.ERROR_INTERNO, null, request);
    }

    private ResponseEntity<ProblemDetail> paymentProblem(Kind kind, Integer retryAfter, HttpServletRequest request) {
        var definition = switch (kind) {
            case SOLICITUD_INVALIDA -> new Definition(HttpStatus.BAD_REQUEST,
                    "Solicitud inválida", "Revise el formato de la solicitud.");
            case TOKEN_INVALIDO -> new Definition(HttpStatus.UNAUTHORIZED,
                    "Token inválido", "Presente un token válido.");
            case PERMISO_INSUFICIENTE -> new Definition(HttpStatus.FORBIDDEN,
                    "Permiso insuficiente", "La operación no está autorizada.");
            case RECURSO_NO_ENCONTRADO -> new Definition(HttpStatus.NOT_FOUND,
                    "Recurso no encontrado", "Revise el identificador.");
            case CLAVE_IDEMPOTENCIA_EN_USO -> new Definition(HttpStatus.CONFLICT,
                    "Clave de idempotencia en uso", "La clave ya corresponde a una orden con datos distintos.");
            case PAGO_NO_ADMITIDO -> new Definition(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Orden de pago no admitida", "Revise las condiciones del pago.");
            case ESTADO_INCOMPATIBLE -> new Definition(HttpStatus.CONFLICT,
                    "Estado incompatible", "Consulte el estado vigente.");
            case EVIDENCIA_YA_ASOCIADA -> new Definition(HttpStatus.CONFLICT,
                    "Evidencia ya asociada", "El comprobante está asociado a otro pago.");
            case VENTANA_CORE_CERRADA -> new Definition(HttpStatus.SERVICE_UNAVAILABLE,
                    "Ventana del Core cerrada", "La ventana cerró y el diferimiento no está habilitado para el piloto.");
            case SERVICIO_NO_DISPONIBLE -> new Definition(HttpStatus.SERVICE_UNAVAILABLE,
                    "Servicio temporalmente no disponible",
                    "Verifique el estado y, si repite el registro, conserve la clave de idempotencia.");
            case ERROR_INTERNO -> new Definition(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno", "Consulte con soporte e indique el valor de X-Bank-Trace-Id.");
        };
        var headers = new HttpHeaders();
        if (retryAfter != null) {
            headers.set(HttpHeaders.RETRY_AFTER, Integer.toString(retryAfter));
        }
        if (definition.status() == HttpStatus.UNAUTHORIZED) {
            headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return problem(definition.status(), kind, definition.title(), definition.detail(), headers, request);
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatusCode status, Kind kind, String title, String detail,
                                                  HttpHeaders headers, HttpServletRequest request) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        String slug = kind.name().toLowerCase(Locale.ROOT).replace('_', '-');
        body.setType(URI.create("https://api.banco.example/problems/" + slug));
        body.setTitle(title);
        body.setProperty("code", kind.name());
        body.setProperty("correlationId", request.getAttribute(CorrelationFilter.RESPONSE_CORRELATION_ATTRIBUTE));
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    private record Definition(HttpStatus status, String title, String detail) {}
}
