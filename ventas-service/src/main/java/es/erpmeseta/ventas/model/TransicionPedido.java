package es.erpmeseta.ventas.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Transiciones del diagrama de estados del pedido (docs/uml/estados.puml).
 * Solo dice desde qué estados se permite cada cambio; las condiciones extra
 * (líneas, cliente ACTIVO, stock) las comprueban los servicios.
 */
public enum TransicionPedido {
    CONFIRMAR("confirmar", EstadoPedidoVenta.CONFIRMADO, EnumSet.of(EstadoPedidoVenta.BORRADOR)),
    SERVIR("servir", EstadoPedidoVenta.SERVIDO, EnumSet.of(EstadoPedidoVenta.CONFIRMADO)),
    CANCELAR("cancelar", EstadoPedidoVenta.CANCELADO,
            EnumSet.of(EstadoPedidoVenta.BORRADOR, EstadoPedidoVenta.CONFIRMADO)),
    FACTURAR("facturar", EstadoPedidoVenta.FACTURADO, EnumSet.of(EstadoPedidoVenta.SERVIDO));

    private final String accion;
    private final EstadoPedidoVenta destino;
    private final Set<EstadoPedidoVenta> origenes;

    TransicionPedido(String accion, EstadoPedidoVenta destino, Set<EstadoPedidoVenta> origenes) {
        this.accion = accion;
        this.destino = destino;
        this.origenes = origenes;
    }

    public boolean permiteDesde(EstadoPedidoVenta estado) {
        return origenes.contains(estado);
    }

    public EstadoPedidoVenta destino() {
        return destino;
    }

    /** Mensaje para el 409 cuando la transición no procede desde el estado actual. */
    public String motivoRechazo(String numeroPedido, EstadoPedidoVenta estadoActual) {
        if (estadoActual == destino) {
            return "El pedido " + numeroPedido + " ya está " + destino + ".";
        }
        return "No se puede " + accion + " el pedido " + numeroPedido + " en estado " + estadoActual + ".";
    }
}
