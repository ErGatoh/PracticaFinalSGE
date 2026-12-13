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

        try {
            resolverInciertas(pedido, lineas, porLinea);
            List<LineaPedidoVenta> pendientes = lineas.stream()
                    .filter(linea -> !aceptada(porLinea.get(linea.getId())))
                    .toList();
            comprobarStock(pendientes);
            for (LineaPedidoVenta linea : pendientes) {
                Salida salida = salidaDe(pedido, linea, referenciaNueva(pedido, linea));
                try {
                    inventario.registrarSalida(salida);
                } catch (SalidaIncierta error) {
                    apuntar(porLinea, pedido, linea, salida.referenciaLinea(), Estado.INCIERTA);
                    throw error;
                }
                apuntar(porLinea, pedido, linea, salida.referenciaLinea(), Estado.ACEPTADA);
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
     * Consulta la línea exacta antes de reenviar una salida incierta con las mismas referencias.
     * El POST acordado permite resolverla aunque, tras la primera petición, el stock ya sea cero.
     */
    private void resolverInciertas(PedidoVenta pedido, List<LineaPedidoVenta> lineas, Map<Long, SalidaPedido> porLinea) {
        for (LineaPedidoVenta linea : lineas) {
            SalidaPedido registro = porLinea.get(linea.getId());
            if (registro == null || registro.getEstado() != Estado.INCIERTA) {
                continue;
            }
            if (registro.getReferenciaLinea() == null) {
                throw new ErrorVentas(Tipo.CONFLICTO,
                        "Hay una salida anterior sin referencia de línea. Comprueba el movimiento en Inventario antes de reintentar.");
            }
            Salida salida = salidaDe(pedido, linea, registro.getReferenciaLinea());
            if (!inventario.salidaRegistrada(salida)) {
                inventario.registrarSalida(salida);
            }
            registro.marcar(Estado.ACEPTADA);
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

    private void apuntar(Map<Long, SalidaPedido> porLinea, PedidoVenta pedido, LineaPedidoVenta linea,
                         String referenciaLinea, Estado estado) {
        SalidaPedido registro = porLinea.get(linea.getId());
        if (registro == null) {
            registro = registros.save(new SalidaPedido(pedido.getId(), linea.getId(), linea.getProductoId(),
                    linea.getCantidad(), referenciaLinea, estado));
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

    private static String referenciaNueva(PedidoVenta pedido, LineaPedidoVenta linea) {
        String referencia = pedido.getNumero() + "-" + linea.getId();
        return referencia.length() <= 30 ? referencia : "linea-" + linea.getId();
    }

    private static Salida salidaDe(PedidoVenta pedido, LineaPedidoVenta linea, String referenciaLinea) {
        return new Salida(pedido.getNumero(), referenciaLinea, linea.getProductoId(), linea.getCantidad());
    }
}
