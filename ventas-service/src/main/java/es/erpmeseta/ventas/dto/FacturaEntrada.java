package es.erpmeseta.ventas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record FacturaEntrada(@NotNull @Positive Long pedidoId) {}
