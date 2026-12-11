package es.erpmeseta.ventas.dto;

import java.math.BigDecimal;

/** Punto de una serie temporal o de una clasificación. */
public record EstadisticaPunto(String etiqueta, BigDecimal valor) {
}
