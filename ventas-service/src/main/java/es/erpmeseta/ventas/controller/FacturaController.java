package es.erpmeseta.ventas.controller;

import es.erpmeseta.ventas.dto.CobroEntrada;
import es.erpmeseta.ventas.dto.CobroRespuesta;
import es.erpmeseta.ventas.dto.FacturaEntrada;
import es.erpmeseta.ventas.dto.FacturaRespuesta;
import es.erpmeseta.ventas.model.EstadoFactura;
import es.erpmeseta.ventas.service.FacturaService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/facturas")
public class FacturaController {
    private final FacturaService servicio;

    public FacturaController(FacturaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(operationId = "listarFacturas")
    public List<FacturaRespuesta> listar(@RequestParam(required = false) @Positive Long clienteId,
                                         @RequestParam(required = false) EstadoFactura estado) {
        return servicio.listar(clienteId, estado);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "crearFactura")
    public FacturaRespuesta emitir(@RequestBody @Valid FacturaEntrada entrada) {
        return servicio.emitir(entrada.pedidoId());
    }

    @PostMapping("/{id}/cobros")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "registrarCobro")
    public CobroRespuesta registrarCobro(@PathVariable @Positive Long id,
                                         @RequestBody @Valid CobroEntrada entrada) {
        return servicio.registrarCobro(id, entrada);
    }

    @PostMapping("/{id}/anular")
    @Operation(operationId = "anularFactura")
    public FacturaRespuesta anular(@PathVariable @Positive Long id) {
        return servicio.anular(id);
    }
}
