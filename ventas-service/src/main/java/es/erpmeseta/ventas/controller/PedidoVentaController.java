package es.erpmeseta.ventas.controller;

import es.erpmeseta.ventas.dto.Pedido;
import es.erpmeseta.ventas.dto.PedidoEntrada;
import es.erpmeseta.ventas.dto.PrecioProductoPedido;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.service.PedidoVentaService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoVentaController {
    private final PedidoVentaService servicio;

    public PedidoVentaController(PedidoVentaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(operationId = "listarPedidos")
    public List<Pedido> listar(@RequestParam(required = false) @Positive Long clienteId,
                               @RequestParam(required = false) EstadoPedidoVenta estado,
                               @RequestParam(required = false) @Positive Long comercialId,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.listar(clienteId, estado, comercialId, desde, hasta);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "obtenerPedido")
    public Pedido consultar(@PathVariable @Positive Long id) {
        return servicio.consultar(id);
    }

    @GetMapping("/productos/{productoId}/precio")
    @Operation(operationId = "consultarPrecioProductoPedido", summary = "Consultar precio e IVA para estimar una línea")
    public PrecioProductoPedido consultarPrecioProducto(@PathVariable @Positive Long productoId) {
        return servicio.consultarPrecioProducto(productoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "crearPedido")
    public Pedido crear(@RequestBody @Valid PedidoEntrada entrada) {
        return servicio.crear(entrada);
    }

    @PutMapping("/{id}")
    @Operation(operationId = "actualizarPedido")
    public Pedido actualizar(@PathVariable @Positive Long id, @RequestBody @Valid PedidoEntrada entrada) {
        return servicio.actualizar(id, entrada);
    }
}
