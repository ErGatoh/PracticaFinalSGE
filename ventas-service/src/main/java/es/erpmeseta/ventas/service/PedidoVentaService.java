package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.client.CatalogoVentas;
import es.erpmeseta.ventas.dto.Pedido;
import es.erpmeseta.ventas.dto.PedidoEntrada;
import es.erpmeseta.ventas.dto.PedidoEntrada.LineaEntrada;
import es.erpmeseta.ventas.dto.PrecioProductoPedido;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoVentaService {
    // Los importes del pedido se guardan en columnas DECIMAL(19,2).
    private static final BigDecimal MAXIMO_TOTAL = new BigDecimal("99999999999999999.99");

    private final PedidoVentaRepository pedidos;
    private final NumeracionVenta numeracion;
    private final CatalogoVentas catalogo;
    private final Clock reloj;

    public PedidoVentaService(PedidoVentaRepository pedidos, NumeracionVenta numeracion,
                              CatalogoVentas catalogo, Clock reloj) {
        this.pedidos = pedidos;
        this.numeracion = numeracion;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    @Transactional
    public Pedido crear(PedidoEntrada entrada) {
        validarReferencias(entrada);
        List<LineaPedidoVenta> lineas = prepararLineas(entrada);
        LocalDate fecha = LocalDate.now(reloj);
        String numero = numeracion.siguientePedido(fecha.getYear());
        PedidoVenta pedido = new PedidoVenta(numero, fecha, entrada.clienteId(),
                entrada.comercialId(), entrada.observaciones(), lineas);
        validarTotal(pedido);
        return Pedido.desde(pedidos.saveAndFlush(pedido));
    }

    @Transactional
    public Pedido actualizar(Long id, PedidoEntrada entrada) {
        PedidoVenta pedido = pedidos.buscarParaActualizar(id).orElseThrow(
                () -> noEncontrado("Pedido", id));
        if (!pedido.esEditable()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "Solo se pueden editar pedidos en BORRADOR.");
        }
        validarReferencias(entrada);
        pedido.editarBorrador(entrada.clienteId(), entrada.comercialId(), entrada.observaciones(),
                prepararLineas(entrada));
        validarTotal(pedido);
        pedidos.flush();
        return Pedido.desde(pedido);
    }

    @Transactional(readOnly = true)
    public Pedido consultar(Long id) {
        return Pedido.desde(pedidos.findById(id).orElseThrow(() -> noEncontrado("Pedido", id)));
    }

    public PrecioProductoPedido consultarPrecioProducto(Long id) {
        var producto = buscarProducto(id);
        return new PrecioProductoPedido(producto.precioVenta(), producto.iva());
    }

    @Transactional(readOnly = true)
    public List<Pedido> listar(Long clienteId, EstadoPedidoVenta estado, Long comercialId,
                               LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS, "'desde' debe ser anterior o igual a 'hasta'.");
        }
        return pedidos.buscarConFiltros(clienteId, estado, comercialId, desde, hasta).stream()
                .map(Pedido::desde).toList();
    }

    private void validarReferencias(PedidoEntrada entrada) {
        var cliente = catalogo.buscarCliente(entrada.clienteId())
                .orElseThrow(() -> noEncontrado("Cliente", entrada.clienteId()));
        if (!cliente.activo()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El cliente debe estar ACTIVO.");
        }
        var comercial = catalogo.buscarComercial(entrada.comercialId())
                .orElseThrow(() -> noEncontrado("Empleado", entrada.comercialId()));
        if (!"COMERCIAL".equals(comercial.rol())) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El empleado debe tener el rol COMERCIAL.");
        }
    }

    private List<LineaPedidoVenta> prepararLineas(PedidoEntrada entrada) {
        return entrada.lineas().stream().map(this::prepararLinea).toList();
    }

    private void validarTotal(PedidoVenta pedido) {
        if (pedido.getTotal().compareTo(MAXIMO_TOTAL) > 0) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS, "El importe total del pedido supera el máximo permitido.");
        }
    }

    private LineaPedidoVenta prepararLinea(LineaEntrada linea) {
        if (linea.descuento().stripTrailingZeros().scale() > 2) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS, "El descuento admite hasta dos decimales.");
        }
        var producto = buscarProducto(linea.productoId());
        return new LineaPedidoVenta(linea.productoId(), producto.descripcion(), linea.cantidad(),
                producto.precioVenta(), linea.descuento(), producto.iva());
    }

    private CatalogoVentas.Producto buscarProducto(Long id) {
        return catalogo.buscarProducto(id).orElseThrow(() -> noEncontrado("Producto", id));
    }

    private ErrorVentas noEncontrado(String recurso, Long id) {
        return new ErrorVentas(Tipo.NO_ENCONTRADO, recurso + " " + id + " no encontrado.");
    }
}
