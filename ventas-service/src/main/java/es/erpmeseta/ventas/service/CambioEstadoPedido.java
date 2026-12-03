package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.TransicionPedido;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import org.springframework.stereotype.Component;

/**
 * Pasos comunes de cualquier cambio de estado: bloquear el pedido, comprobar el diagrama
 * y aplicar el nuevo estado. Lo usan TransicionPedidoService y PedidoFacturacionService.
 * Se llama siempre dentro de la transacción del servicio que lo usa.
 */
@Component
class CambioEstadoPedido {
    private final PedidoVentaRepository pedidos;

    CambioEstadoPedido(PedidoVentaRepository pedidos) {
        this.pedidos = pedidos;
    }

    /** Bloqueo de escritura: dos peticiones a la vez sobre el mismo pedido se ejecutan en orden. */
    PedidoVenta bloquear(Long id) {
        return pedidos.buscarParaActualizar(id).orElseThrow(
                () -> new ErrorVentas(Tipo.NO_ENCONTRADO, "Pedido " + id + " no encontrado."));
    }

    void comprobar(PedidoVenta pedido, TransicionPedido transicion) {
        if (!transicion.permiteDesde(pedido.getEstado())) {
            throw new ErrorVentas(Tipo.CONFLICTO,
                    transicion.motivoRechazo(pedido.getNumero(), pedido.getEstado()));
        }
    }

    void aplicar(PedidoVenta pedido, TransicionPedido transicion) {
        pedido.cambiarEstado(transicion.destino());
        pedidos.flush();
    }
}
