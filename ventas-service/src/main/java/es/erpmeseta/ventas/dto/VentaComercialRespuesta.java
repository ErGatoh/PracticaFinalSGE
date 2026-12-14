package es.erpmeseta.ventas.dto;

import java.math.BigDecimal;

/** Total mensual facturado por comercial para la integración I9 con RRHH. */
public record VentaComercialRespuesta(Long comercialId, BigDecimal totalFacturado) {
}
