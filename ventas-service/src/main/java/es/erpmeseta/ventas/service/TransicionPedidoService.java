package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.client.CatalogoVentas;
import es.erpmeseta.ventas.dto.Pedido;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.TransicionPedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirmar, servir y cancelar pedidos según el diagrama de estados.
 * El alta y la edición están en PedidoVentaService (paquete A).
 */
@Service
public class TransicionPedidoService {
    private final CambioEstadoPedido estados;
    private final CatalogoVentas catalogo;
    private final SalidaPedidoService salidas;

    public TransicionPedidoService(CambioEstadoPedido estados, CatalogoVentas catalogo,
                                   SalidaPedidoService salidas) {
        this.estados = estados;
        this.catalogo = catalogo;
        this.salidas = salidas;
    }

    /** BORRADOR → CONFIRMADO. Exige al menos una línea y que el cliente siga ACTIVO en CRM (I1). */
    @Transactional
    public Pedido confirmar(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.CONFIRMAR);
        if (pedido.getLineas().isEmpty()) {
            throw new ErrorVentas(Tipo.CONFLICTO,
                    "El pedido " + pedido.getNumero() + " necesita al menos una línea para confirmarse.");
        }
        // I1: el cliente pudo cambiar de estado en CRM desde que se creó el borrador.
        // Con CRM caído, CatalogoVentas responde 503 y el pedido sigue en BORRADOR.
        var cliente = catalogo.buscarCliente(pedido.getClienteId()).orElseThrow(() -> new ErrorVentas(
                Tipo.NO_ENCONTRADO, "Cliente " + pedido.getClienteId() + " no encontrado."));
        if (!cliente.activo()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El cliente debe estar ACTIVO para confirmar el pedido.");
        }
        estados.aplicar(pedido, TransicionPedido.CONFIRMAR);
        return Pedido.desde(pedido);
    }

    /**
     * CONFIRMADO → SERVIDO. Registra en Inventario una SALIDA por línea (I2) y solo marca SERVIDO
     * cuando están todas. Si algo falla, el pedido sigue CONFIRMADO; noRollbackFor conserva el
     * registro de las salidas que Inventario ya aceptó, porque Ventas no puede deshacerlas.
     */
    @Transactional(noRollbackFor = ErrorVentas.class)
    public Pedido servir(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.SERVIR);
        salidas.registrarPendientes(pedido);
        estados.aplicar(pedido, TransicionPedido.SERVIR);
        return Pedido.desde(pedido);
    }

    /** BORRADOR o CONFIRMADO → CANCELADO, siempre que no haya salidas ya enviadas a Inventario. */
    @Transactional
    public Pedido cancelar(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.CANCELAR);
        if (salidas.tieneSalidas(pedido.getId())) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El pedido " + pedido.getNumero()
                    + " ya tiene salidas registradas en Inventario. Vuelve a servirlo para completarlo.");
        }
        estados.aplicar(pedido, TransicionPedido.CANCELAR);
        return Pedido.desde(pedido);
    }
}
