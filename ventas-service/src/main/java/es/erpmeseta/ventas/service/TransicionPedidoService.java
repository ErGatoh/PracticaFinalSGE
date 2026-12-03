package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.client.CatalogoVentas;
import es.erpmeseta.ventas.client.SalidasInventario;
import es.erpmeseta.ventas.client.SalidasInventario.Salida;
import es.erpmeseta.ventas.dto.Pedido;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.TransicionPedido;
import java.util.List;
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
    private final SalidasInventario inventario;

    public TransicionPedidoService(CambioEstadoPedido estados, CatalogoVentas catalogo,
                                   SalidasInventario inventario) {
        this.estados = estados;
        this.catalogo = catalogo;
        this.inventario = inventario;
    }

    /** BORRADOR → CONFIRMADO. Exige al menos una línea y cliente ACTIVO. */
    @Transactional
    public Pedido confirmar(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.CONFIRMAR);
        if (pedido.getLineas().isEmpty()) {
            throw new ErrorVentas(Tipo.CONFLICTO,
                    "El pedido " + pedido.getNumero() + " necesita al menos una línea para confirmarse.");
        }
        // I1: el cliente pudo cambiar de estado en CRM desde que se creó el borrador.
        var cliente = catalogo.buscarCliente(pedido.getClienteId()).orElseThrow(() -> new ErrorVentas(
                Tipo.NO_ENCONTRADO, "Cliente " + pedido.getClienteId() + " no encontrado."));
        if (!cliente.activo()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El cliente debe estar ACTIVO para confirmar el pedido.");
        }
        estados.aplicar(pedido, TransicionPedido.CONFIRMAR);
        return Pedido.desde(pedido);
    }

    /**
     * CONFIRMADO → SERVIDO. Registra una SALIDA por línea en Inventario (I2).
     * Si falta stock, Inventario responde 409: la transacción se deshace y el pedido sigue CONFIRMADO.
     */
    @Transactional
    public Pedido servir(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.SERVIR);
        List<Salida> salidas = pedido.getLineas().stream()
                .map(linea -> new Salida(linea.getProductoId(), linea.getCantidad()))
                .toList();
        inventario.registrarSalidas(pedido.getNumero(), salidas);
        estados.aplicar(pedido, TransicionPedido.SERVIR);
        return Pedido.desde(pedido);
    }

    /** BORRADOR o CONFIRMADO → CANCELADO. No genera movimientos de stock. */
    @Transactional
    public Pedido cancelar(Long id) {
        PedidoVenta pedido = estados.bloquear(id);
        estados.comprobar(pedido, TransicionPedido.CANCELAR);
        estados.aplicar(pedido, TransicionPedido.CANCELAR);
        return Pedido.desde(pedido);
    }
}
