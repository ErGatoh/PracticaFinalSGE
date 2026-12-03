package es.erpmeseta.ventas.controller;

import es.erpmeseta.ventas.dto.Pedido;
import es.erpmeseta.ventas.service.TransicionPedidoService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cambios de estado del pedido. Sin cuerpo de petición; responden el Pedido actualizado. */
@RestController
@RequestMapping("/api/pedidos/{id}")
public class PedidoTransicionController {
    private final TransicionPedidoService servicio;

    public PedidoTransicionController(TransicionPedidoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/confirmar")
    @Operation(operationId = "confirmarPedido")
    public Pedido confirmar(@PathVariable @Positive Long id) {
        return servicio.confirmar(id);
    }

    @PostMapping("/servir")
    @Operation(operationId = "servirPedido")
    public Pedido servir(@PathVariable @Positive Long id) {
        return servicio.servir(id);
    }

    @PostMapping("/cancelar")
    @Operation(operationId = "cancelarPedido")
    public Pedido cancelar(@PathVariable @Positive Long id) {
        return servicio.cancelar(id);
    }
}
