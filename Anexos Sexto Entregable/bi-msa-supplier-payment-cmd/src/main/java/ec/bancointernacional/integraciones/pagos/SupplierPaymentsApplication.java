package ec.bancointernacional.integraciones.pagos;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SupplierPaymentsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupplierPaymentsApplication.class, args);
    }

    @Bean
    Clock paymentClock() {
        return Clock.systemUTC();
    }
}
