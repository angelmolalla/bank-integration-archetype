package ec.bancointernacional.integraciones.pagos.adapter.soap;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Instruction;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Core local SOAP. Conserva los débitos y omite cualquier referencia al canal de origen. */
@Component
@ConditionalOnProperty(name = "payments.demo-enabled", havingValue = "true", matchIfMissing = true)
public class WsTransferenciaSimulator {

    private static final String PATH = "/WS_Transferencia";
    private static final ZoneId BANK_ZONE = ZoneId.of("America/Guayaquil");
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Mode mode;
    private final Duration timeout;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private HttpServer server;

    public WsTransferenciaSimulator(JdbcTemplate jdbc, Clock clock,
            @Value("${payments.simulator.mode}") Mode mode,
            @Value("${payments.core-timeout}") Duration timeout) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.mode = mode;
        this.timeout = timeout;
    }

    @PostConstruct
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(PATH, this::handle);
        server.setExecutor(executor);
        server.start();
    }

    @PreDestroy
    void stop() {
        if (server != null) {
            server.stop(0);
        }
        executor.shutdownNow();
    }

    public URI uri() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + PATH);
    }

    private void handle(HttpExchange exchange) {
        try (exchange) {
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            Map<String, String> result;
            try {
                var request = SoapEnvelope.read(exchange.getRequestBody().readNBytes(8193), "WS_Transferencia");
                result = mode == Mode.ERROR_99 ? Map.of("codigo", "99") : debit(request);
            } catch (RuntimeException invalidOrUnavailable) {
                result = Map.of("codigo", "99");
            }
            boolean debitCommitted = "00".equals(result.get("codigo"));
            if (mode == Mode.TIMEOUT_AFTER_DEBIT && debitCommitted) {
                // El INSERT anterior ya está confirmado cuando el adaptador deja de esperar.
                Thread.sleep(timeout.plusSeconds(1));
            }
            byte[] body = SoapEnvelope.write("WS_TransferenciaResponse", result).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/xml; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            var response = exchange.getResponseBody();
            if (mode == Mode.TIMEOUT_DURING_BODY && debitCommitted) {
                response.write(body, 0, 1);
                response.flush();
                Thread.sleep(timeout.plusSeconds(1));
                response.write(body, 1, body.length - 1);
            } else {
                response.write(body);
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (IOException connectionClosed) {
            // En el caso de timeout, el cliente puede haber cerrado la conexión antes de responder.
        }
    }

    private Map<String, String> debit(Map<String, String> request) {
        UUID receipt = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO demo_core_debit (receipt, source_account_id, destination_type,
                    account_number, bank_code, amount_minor, currency, booked_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, receipt.toString(), request.get("cuentaOrigen"), request.get("tipoDestino"),
                request.get("cuentaDestino"), request.get("bancoDestino"),
                Long.parseLong(request.get("montoCentavos")), request.get("moneda"),
                clock.instant().atOffset(ZoneOffset.UTC));
        return Map.of("codigo", "00", "comprobante", receipt.toString());
    }

    public List<DebitEvidence> findDebits(String account, LocalDate day) {
        var from = day.atStartOfDay(BANK_ZONE).toOffsetDateTime();
        var until = day.plusDays(1).atStartOfDay(BANK_ZONE).toOffsetDateTime();
        return jdbc.query("""
                SELECT receipt, booked_at FROM demo_core_debit
                WHERE source_account_id = ? AND booked_at >= ? AND booked_at < ? ORDER BY booked_at
                """, (row, number) -> new DebitEvidence(UUID.fromString(row.getString("receipt")),
                row.getObject("booked_at", OffsetDateTime.class).toInstant()), account, from, until);
    }

    public boolean matches(UUID receipt, Instruction instruction, Instant createdAt) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM demo_core_debit WHERE receipt = ? AND source_account_id = ?
                    AND destination_type = ? AND account_number = ?
                    AND (bank_code = ? OR (bank_code IS NULL AND ? IS NULL))
                    AND amount_minor = ? AND currency = ? AND booked_at >= ?
                """, Integer.class, receipt.toString(), instruction.sourceAccountId(), instruction.type().name(),
                instruction.accountNumber(), instruction.bankCode(), instruction.bankCode(), instruction.amountMinor(),
                instruction.currency(), createdAt.atOffset(ZoneOffset.UTC));
        return count != null && count == 1;
    }

    public record DebitEvidence(UUID receipt, Instant bookedAt) {}
    public enum Mode { OK, TIMEOUT_AFTER_DEBIT, TIMEOUT_DURING_BODY, ERROR_99 }
}
