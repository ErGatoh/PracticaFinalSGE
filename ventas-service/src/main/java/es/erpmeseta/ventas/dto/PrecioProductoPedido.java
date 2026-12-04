package es.erpmeseta.ventas.dto;

import java.math.BigDecimal;

public record PrecioProductoPedido(BigDecimal precioUnitario, int iva) {}
