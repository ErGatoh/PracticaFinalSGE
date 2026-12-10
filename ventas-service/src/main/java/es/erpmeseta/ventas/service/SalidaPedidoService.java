package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.client.SalidaIncierta;
import es.erpmeseta.ventas.client.SalidasInventario;
import es.erpmeseta.ventas.client.SalidasInventario.Salida;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.SalidaPedido;
import es.erpmeseta.ventas.model.SalidaPedido.Estado;
import es.erpmeseta.ventas.repository.SalidaPedidoRepository;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Salidas de stock al servir un pedido (I2): una SALIDA por línea con el número PV como referencia.
 * Inventario registra cada salida por separado y Ventas no puede deshacer las que ya aceptó,
 * así que se apunta cada salida en salidas_pedido. Al volver a servir solo se envían las que faltan.
 * Sin @Transactional propio: se ejecuta dentro de TransicionPedidoService.servir, que conserva
 * estos registros aunque el servicio termine con error.
 */
@Service
public class SalidaPedidoService {
    private final SalidasInventario inventario;
    private final SalidaPedidoRepository registros;

    public SalidaPedidoService(SalidasInventario inventario, SalidaPedidoRepository registros) {
        this.inventario = inventario;
        this.registros = registros;
    }

    /** Envía las salidas pendientes. Si no se completan todas, lanza el error y el pedido no cambia de estado. */
    public void registrarPendientes(PedidoVenta pedido) {
        Map<Long, SalidaPedido> porLinea = new HashMap<>();
        registros.findByPedidoId(pedido.getId()).forEach(registro -> porLinea.put(registro.getLineaId(), registro));
        List<LineaPedidoVenta> lineas = pedido.getLineas();

        resolverInciertas(pedido, lineas, porLinea);
        List<LineaPedidoVenta> pendientes = lineas.stream()
                .filter(linea -> !aceptada(porLinea.get(linea.getId())))
                .toList();
        try {
            comprobarStock(pendientes);
            for (LineaPedidoVenta linea : pendientes) {
                try {
                    inventario.registrarSalida(salidaDe(pedido, linea));
                } catch (SalidaIncierta error) {
                    apuntar(porLinea, pedido, linea, Estado.INCIERTA);
                    throw error;
                }
                apuntar(porLinea, pedido, linea, Estado.ACEPTADA);
            }
        } catch (ErrorVentas error) {
            throw conProgreso(error, porLinea, lineas.size());
        }
    }

    /** Un pedido con salidas ya enviadas no se puede cancelar sin devolver antes el stock en Inventario. */
    public boolean tieneSalidas(Long pedidoId) {
        return pedidoId != null && registros.existsByPedidoId(pedidoId);
    }

    /**
     * Una salida INCIERTA se envió sin respuesta. Antes de repetirla se pregunta a Inventario:
     * si tiene más salidas iguales (referencia, producto y cantidad) que las ya aceptadas, esta también llegó.
     */
    private void resolverInciertas(PedidoVenta pedido, List<LineaPedidoVenta> lineas, Map<Long, SalidaPedido> porLinea) {
        for (LineaPedidoVenta linea : lineas) {
            SalidaPedido registro = porLinea.get(linea.getId());
            if (registro == null || registro.getEstado() != Estado.INCIERTA) {
                continue;
            }
            long yaAceptadas = porLinea.values().stream()
                    .filter(otro -> aceptada(otro) && otro.getProductoId().equals(linea.getProductoId())
                            && otro.getCantidad() == linea.getCantidad())
                    .count();
            if (inventario.contarSalidas(salidaDe(pedido, linea)) > yaAceptadas) {
                registro.marcar(Estado.ACEPTADA);
            }
        }
    }

    /** Comprueba todo el stock antes de enviar nada, sumando las líneas del mismo producto. */
    private void comprobarStock(List<LineaPedidoVenta> pendientes) {
        Map<Long, Long> solicitado = new LinkedHashMap<>();
        pendientes.forEach(linea -> solicitado.merge(linea.getProductoId(), (long) linea.getCantidad(), Long::sum));
        solicitado.forEach((productoId, cantidad) -> {
            int disponible = inventario.stockDisponible(productoId);
            if (disponible < cantidad) {
                throw new ErrorVentas(Tipo.CONFLICTO, "Stock insuficiente del producto " + productoId
                        + ": disponible " + disponible + ", solicitado " + cantidad + ".");
            }
        });
    }

    private void apuntar(Map<Long, SalidaPedido> porLinea, PedidoVenta pedido, LineaPedidoVenta linea, Estado estado) {
        SalidaPedido registro = porLinea.get(linea.getId());
        if (registro == null) {
            registro = registros.save(new SalidaPedido(pedido.getId(), linea.getId(), linea.getProductoId(),
                    linea.getCantidad(), estado));
            porLinea.put(linea.getId(), registro);
        } else {
            registro.marcar(estado);
        }
    }

    private static ErrorVentas conProgreso(ErrorVentas error, Map<Long, SalidaPedido> porLinea, int totalLineas) {
        long aceptadas = porLinea.values().stream().filter(SalidaPedidoService::aceptada).count();
        if (aceptadas == 0) {
            return error;
        }
        return new ErrorVentas(error.getTipo(), error.getMessage() + " Ya se registró la salida de " + aceptadas
                + " de " + totalLineas + " líneas; al volver a servir no se repetirán.");
    }

    private static boolean aceptada(SalidaPedido registro) {
        return registro != null && registro.getEstado() == Estado.ACEPTADA;
    }

    private static Salida salidaDe(PedidoVenta pedido, LineaPedidoVenta linea) {
        return new Salida(pedido.getNumero(), linea.getProductoId(), linea.getCantidad());
    }
}
