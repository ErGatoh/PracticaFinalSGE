package es.erpmeseta.ventas.client;

import es.erpmeseta.ventas.exception.ErrorVentas;

/**
 * La petición de SALIDA se envió, pero Inventario no respondió (tiempo agotado o error 5xx).
 * No se sabe si la registró: antes de repetirla hay que consultar su historial. Se responde 503.
 */
public class SalidaIncierta extends ErrorVentas {
    public SalidaIncierta(String mensaje) {
        super(Tipo.DEPENDENCIA_NO_DISPONIBLE, mensaje);
    }
}
