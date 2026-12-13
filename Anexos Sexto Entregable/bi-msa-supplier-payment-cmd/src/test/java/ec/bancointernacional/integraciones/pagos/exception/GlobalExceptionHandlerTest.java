package ec.bancointernacional.integraciones.pagos.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.CannotGetJdbcConnectionException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void reportsUnexpectedFailureAsProblemDetailWithoutInternalData() {
        try (var ignored = MDC.putCloseable("correlationId", "corr-error-500")) {
            var response = handler.handleRequest(new IllegalStateException("detalle interno"));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(response.getBody().getProperties())
                    .containsEntry("code", "ERROR_INTERNO").containsEntry("correlationId", "corr-error-500");
            assertThat(response.getBody().getDetail()).doesNotContain("detalle interno");
        }
    }

    @Test
    void reportsUnavailableDatabaseAsServiceUnavailable() {
        var response = handler.handleUnavailable(new CannotGetJdbcConnectionException("configuración privada"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().getProperties()).containsEntry("code", "SERVICIO_NO_DISPONIBLE");
        assertThat(response.getBody().getDetail()).doesNotContain("configuración privada");
    }
}
