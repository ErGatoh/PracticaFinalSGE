package es.erpmeseta.ventas;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class VentasApplication {
    public static void main(String[] args) {
        SpringApplication.run(VentasApplication.class, args);
    }

    @Bean
    Clock relojVentas() {
        return Clock.system(ZoneId.of("Europe/Madrid"));
    }
}
