package es.erpmeseta.ventas.client;

import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Clientes semilla del enunciado. Los NIF son ficticios, como el del ejemplo de OpenAPI. */
@Component
@Profile("local")
class DatosFiscalesLocal implements DatosFiscales {
    private static final Map<Long, ClienteFiscal> CLIENTES = Map.of(
            1L, new ClienteFiscal("B00000001", "Talleres Duero"),
            2L, new ClienteFiscal("B00000002", "Gestoría Pisuerga"),
            3L, new ClienteFiscal("B00000000", "Academia Tormes"),
            4L, new ClienteFiscal("B00000004", "Hostal Las Murallas"),
            5L, new ClienteFiscal("B00000005", "Construcciones Arlanza"));

    @Override
    public Optional<ClienteFiscal> buscar(Long clienteId) {
        return Optional.ofNullable(CLIENTES.get(clienteId));
    }
}
