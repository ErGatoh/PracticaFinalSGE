package es.erpmeseta.ventas.dto;

import java.util.List;

/** Serie que consume el portal y el cuadro de mando de Ventas. */
public record EstadisticaSerie(String nombre, String etiqueta, List<EstadisticaPunto> puntos) {
    public EstadisticaSerie {
        puntos = List.copyOf(puntos);
    }
}
