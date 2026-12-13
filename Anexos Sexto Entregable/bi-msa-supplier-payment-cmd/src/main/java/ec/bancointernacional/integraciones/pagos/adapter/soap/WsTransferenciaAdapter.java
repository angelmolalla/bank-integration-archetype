package ec.bancointernacional.integraciones.pagos.adapter.soap;

import ec.bancointernacional.integraciones.pagos.domain.Payment.Instruction;
import ec.bancointernacional.integraciones.pagos.domain.TransferGateway;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Adaptador equivalente a bi-msa-payment-resilience en el C4. */
@Component
@ConditionalOnProperty(name = "payments.demo-enabled", havingValue = "true", matchIfMissing = true)
public class WsTransferenciaAdapter implements TransferGateway {

    private final WsTransferenciaSimulator simulator;
    private final HttpClient client;
    private final Duration timeout;

    public WsTransferenciaAdapter(WsTransferenciaSimulator simulator,
                                  @Value("${payments.core-timeout}") Duration timeout) {
        this.simulator = simulator;
        this.timeout = timeout;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(timeout).build();
    }

    @Override
    public Result transfer(Instruction instruction) {
        var fields = new LinkedHashMap<String, String>();
        fields.put("cuentaOrigen", instruction.sourceAccountId());
        fields.put("tipoDestino", instruction.type().name());
        fields.put("cuentaDestino", instruction.accountNumber());
        if (instruction.bankCode() != null) {
            fields.put("bancoDestino", instruction.bankCode());
        }
        fields.put("montoCentavos", Long.toString(instruction.amountMinor()));
        fields.put("moneda", instruction.currency());

        var request = HttpRequest.newBuilder(simulator.uri()).timeout(timeout)
                .header("Content-Type", "text/xml; charset=UTF-8")
                .header("SOAPAction", "\"WS_Transferencia\"")
                .POST(HttpRequest.BodyPublishers.ofString(SoapEnvelope.write("WS_Transferencia", fields))).build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                return Result.uncertain("HTTP_CORE");
            }
            var result = SoapEnvelope.read(response.body(), "WS_TransferenciaResponse");
            if ("00".equals(result.get("codigo")) && result.get("comprobante") != null) {
                return Result.confirmed(UUID.fromString(result.get("comprobante")));
            }
            return Result.uncertain("99".equals(result.get("codigo")) ? "CORE_99" : "RESPUESTA_NO_CONCLUYENTE");
        } catch (HttpTimeoutException error) {
            return Result.uncertain("TIMEOUT");
        } catch (IOException | IllegalArgumentException error) {
            return Result.uncertain("RESPUESTA_NO_CONCLUYENTE");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return Result.uncertain("ENVIO_INTERRUMPIDO");
        }
    }

    @PreDestroy
    void stop() {
        client.close();
    }
}
