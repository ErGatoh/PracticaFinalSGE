package es.erpmeseta.ventas.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** Respuesta con el formato común modulo/generadoEn/kpis/series. */
public record EstadisticasRespuesta(
        String modulo,
        OffsetDateTime generadoEn,
        List<EstadisticaKpi> kpis,
        List<EstadisticaSerie> series) {
    public EstadisticasRespuesta {
        kpis = List.copyOf(kpis);
        series = List.copyOf(series);
    }
}
