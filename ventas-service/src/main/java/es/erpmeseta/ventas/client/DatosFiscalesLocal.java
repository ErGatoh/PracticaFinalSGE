package es.erpmeseta.ventas.client;

import java.util.Map;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Clientes semilla del enunciado para la demo aislada. Los NIF son ficticios, como el del ejemplo
 * de OpenAPI. Con VENTAS_CATALOGO_REST=true los datos llegan de CRM a través de CatalogoVentasRest.
 */
@Component
@ConditionalOnProperty(name = "ventas.catalogo.rest", havingValue = "false", matchIfMissing = true)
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
