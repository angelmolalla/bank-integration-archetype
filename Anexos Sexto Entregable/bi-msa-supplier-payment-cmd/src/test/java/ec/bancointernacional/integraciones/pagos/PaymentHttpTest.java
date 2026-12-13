package ec.bancointernacional.integraciones.pagos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

abstract class PaymentHttpTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    HttpResponse<String> post(String key, String body) throws Exception {
        return send("/v1/payments", "demo-erp", key, "corr-prueba", body);
    }

    HttpResponse<String> send(String path, String bearer, String key, String correlation, String body)
            throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(5));
        if (bearer != null) request.header("Authorization", "Bearer " + bearer);
        if (key != null) request.header("Idempotency-Key", key);
        if (correlation != null) request.header("X-Correlation-Id", correlation);
        if (body != null) {
            request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode body(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    String paymentId(HttpResponse<String> response) {
        return body(response).path("paymentId").asString();
    }

    void awaitStatus(String paymentId, String state) {
        await().atMost(Duration.ofSeconds(12)).untilAsserted(() -> {
            var response = send("/v1/payments/" + paymentId, "demo-erp", null, null, null);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(body(response).path("status").asString()).isEqualTo(state);
        });
    }

    Integer debitCount(long amount) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM demo_core_debit WHERE amount_minor = ?",
                Integer.class, amount);
    }

    String order(long amount) {
        return """
                {
                  "sourceAccountId": "cta_demo_01",
                  "destination": {"type": "INTERNA", "accountNumber": "0000004501"},
                  "amount": {"amountMinor": %d, "currency": "USD"}
                }
                """.formatted(amount);
    }
}
