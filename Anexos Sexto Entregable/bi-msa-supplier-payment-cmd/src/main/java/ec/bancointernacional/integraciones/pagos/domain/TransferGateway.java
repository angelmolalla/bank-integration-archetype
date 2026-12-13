package ec.bancointernacional.integraciones.pagos.domain;

import java.util.UUID;

public interface TransferGateway {
    Result transfer(Payment.Instruction instruction);

    record Result(UUID receipt, String reason) {
        public static Result confirmed(UUID receipt) {
            return new Result(receipt, "CONFIRMADO");
        }

        public static Result uncertain(String reason) {
            return new Result(null, reason);
        }
    }
}
