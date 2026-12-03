package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.TransicionPedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones internas que usa Facturación (paquete C) al emitir una factura.
 * Facturación llama a las dos y crea la factura en una única transacción;
 * por eso exigen una transacción abierta (MANDATORY), igual que NumeracionVenta.
 * Errores: 404 si el pedido no existe y 409 si no está SERVIDO.
 */
@Service
public class PedidoFacturacionService {
    private final CambioEstadoPedido estados;

    public PedidoFacturacionService(CambioEstadoPedido estados) {
        this.estados = estados;
    }

    /**
     * Devuelve el pedido SERVIDO con sus líneas e importes calculados, bloqueado hasta el final
     * de la transacción para que no se facture dos veces a la vez.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PedidoVenta obtenerPedidoServido(Long pedidoId) {
        PedidoVenta pedido = estados.bloquear(pedidoId);
        estados.comprobar(pedido, TransicionPedido.FACTURAR);
        pedido.getLineas(); // Carga las líneas dentro de la transacción.
        return pedido;
    }

    /** SERVIDO → FACTURADO. Se llama tras crear la factura, en la misma transacción. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void marcarFacturado(Long pedidoId) {
        PedidoVenta pedido = estados.bloquear(pedidoId);
        estados.comprobar(pedido, TransicionPedido.FACTURAR);
        estados.aplicar(pedido, TransicionPedido.FACTURAR);
    }
}
