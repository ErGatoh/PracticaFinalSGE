package es.erpmeseta.ventas.client;

import java.util.Optional;

/** Datos de CRM (I1) que se copian a la factura. La implementación local usa datos de prueba. */
public interface DatosFiscales {
    Optional<ClienteFiscal> buscar(Long clienteId);

    record ClienteFiscal(String nif, String razonSocial) {}
}
