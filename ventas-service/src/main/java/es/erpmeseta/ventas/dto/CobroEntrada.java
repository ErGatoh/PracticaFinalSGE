package es.erpmeseta.ventas.dto;

import es.erpmeseta.ventas.model.MetodoPago;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CobroEntrada(
        @NotNull LocalDate fecha,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal importe,
        @NotNull MetodoPago metodo) {}
