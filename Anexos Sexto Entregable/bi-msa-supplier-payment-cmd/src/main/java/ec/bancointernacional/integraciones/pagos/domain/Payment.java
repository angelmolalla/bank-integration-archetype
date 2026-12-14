package ec.bancointernacional.integraciones.pagos.domain;

import java.time.Instant;
import java.util.UUID;

public record Payment(
        UUID id, Owner owner, String creator, Instruction instruction, State state,
        Instant createdAt, Instant updatedAt, Instant earliestExecutionAt, String storedTraceId) {

    public record Owner(String partner, String company) {}

    public record Instruction(
            String sourceAccountId, Destination type, String accountNumber, String bankCode,
            long amountMinor, String currency, String reference) {

        public boolean requiresSeparateApprover() {
            return amountMinor > 1_000_000;
        }
    }

    public enum Destination { INTERNA, INTERBANCARIA }

    public enum State {
        RECIBIDO, PENDIENTE_FIRMA, LISTO_PARA_ENVIO, EN_ESPERA_DE_VENTANA,
        EN_PROCESO, EN_VERIFICACION, EJECUTADO, RECHAZADO
    }
}
