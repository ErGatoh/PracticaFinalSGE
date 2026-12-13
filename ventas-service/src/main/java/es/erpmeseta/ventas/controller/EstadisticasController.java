package es.erpmeseta.ventas.controller;

import es.erpmeseta.ventas.dto.EstadisticasRespuesta;
import es.erpmeseta.ventas.dto.VentaComercialRespuesta;
import es.erpmeseta.ventas.service.EstadisticasService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/estadisticas")
public class EstadisticasController {
    private final EstadisticasService servicio;

    public EstadisticasController(EstadisticasService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(operationId = "estadisticas", summary = "KPIs y series del módulo de Ventas.")
    public EstadisticasRespuesta obtener() {
        return servicio.generar();
    }

    @GetMapping("/ventas-por-comercial")
    @Operation(operationId = "ventasPorComercial",
            summary = "Total mensual por comercial para la integración I9 con RRHH.")
    public List<VentaComercialRespuesta> ventasPorComercial(
            @RequestParam @Min(1) @Max(12) int mes,
            @RequestParam @Min(2000) @Max(9999) int anio) {
        return servicio.ventasPorComercial(mes, anio);
    }
}
