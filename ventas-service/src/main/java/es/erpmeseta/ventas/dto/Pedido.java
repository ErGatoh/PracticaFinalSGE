package es.erpmeseta.ventas.dto;

import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record Pedido(
        Long id, String numero, LocalDate fecha, Long clienteId, Long comercialId,
        EstadoPedidoVenta estado, String observaciones, List<LineaPedido> lineas,
        BigDecimal baseImponible, BigDecimal totalIva, BigDecimal total) {

    public static Pedido desde(PedidoVenta entidad) {
        return new Pedido(entidad.getId(), entidad.getNumero(), entidad.getFecha(),
                entidad.getClienteId(), entidad.getComercialId(), entidad.getEstado(),
                entidad.getObservaciones(),
                entidad.getLineas().stream().map(LineaPedido::desde).toList(),
                entidad.getBaseImponible(), entidad.getTotalIva(), entidad.getTotal());
    }

    public record LineaPedido(
            Long id, Long productoId, String descripcion, int cantidad, BigDecimal precioUnitario,
            BigDecimal descuento, int iva, BigDecimal baseImponible, BigDecimal cuotaIva,
            BigDecimal total) {

        private static LineaPedido desde(LineaPedidoVenta linea) {
            return new LineaPedido(linea.getId(), linea.getProductoId(), linea.getDescripcion(),
                    linea.getCantidad(), linea.getPrecioUnitario(), linea.getDescuento(),
                    linea.getIva(), linea.getBaseImponible(), linea.getCuotaIva(), linea.getTotal());
        }
    }
}
