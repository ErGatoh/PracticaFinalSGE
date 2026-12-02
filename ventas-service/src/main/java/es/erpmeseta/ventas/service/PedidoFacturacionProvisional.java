package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * PROVISIONAL: ocupa el sitio de PedidoFacturacionService (Adrián) con las dos firmas pactadas.
 * Al integrar su servicio, cambia el tipo en FacturaService y borra esta clase.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class PedidoFacturacionProvisional {
    private final PedidoVentaRepository pedidos;

    public PedidoFacturacionProvisional(PedidoVentaRepository pedidos) {
        this.pedidos = pedidos;
    }

    public PedidoVenta obtenerPedidoServido(Long pedidoId) {
        PedidoVenta pedido = pedidos.buscarParaActualizar(pedidoId).orElseThrow(
                () -> new ErrorVentas(Tipo.NO_ENCONTRADO, "Pedido " + pedidoId + " no encontrado."));
        if (pedido.getEstado() != EstadoPedidoVenta.SERVIDO) {
            throw new ErrorVentas(Tipo.CONFLICTO, "Solo se puede facturar un pedido SERVIDO. El pedido "
                    + pedido.getNumero() + " está " + pedido.getEstado() + ".");
        }
        return pedido;
    }

    public void marcarFacturado(Long pedidoId) {
        obtenerPedidoServido(pedidoId).cambiarEstado(EstadoPedidoVenta.FACTURADO);
    }
}
