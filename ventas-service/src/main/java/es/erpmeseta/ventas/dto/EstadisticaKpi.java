package es.erpmeseta.ventas.dto;

import java.math.BigDecimal;

/** Indicador individual del cuadro de mando común del ERP. */
public record EstadisticaKpi(String clave, String etiqueta, BigDecimal valor, String unidad) {
}
