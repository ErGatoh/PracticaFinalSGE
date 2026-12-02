package es.erpmeseta.ventas.dto;

import es.erpmeseta.ventas.model.Cobro;
import es.erpmeseta.ventas.model.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(name = "Cobro")
public record CobroRespuesta(Long id, LocalDate fecha, BigDecimal importe, MetodoPago metodo) {

    public static CobroRespuesta desde(Cobro cobro) {
        return new CobroRespuesta(cobro.getId(), cobro.getFecha(), cobro.getImporte(),
                cobro.getMetodo());
    }
}
