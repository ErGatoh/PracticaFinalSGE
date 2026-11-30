package es.erpmeseta.ventas.dto;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PedidoEntrada(
        @NotNull @Positive Long clienteId,
        @NotNull @Positive Long comercialId,
        @Size(max = 2000) String observaciones,
        @NotNull List<@NotNull @Valid LineaEntrada> lineas) {

    public record LineaEntrada(
            @NotNull @Positive Long productoId,
            @NotNull @Positive Integer cantidad,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal descuento) {}
}
