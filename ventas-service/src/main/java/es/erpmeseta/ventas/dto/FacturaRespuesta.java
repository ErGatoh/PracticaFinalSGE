package es.erpmeseta.ventas.dto;

import es.erpmeseta.ventas.model.EstadoFactura;
import es.erpmeseta.ventas.model.Factura;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(name = "Factura")
public record FacturaRespuesta(
        Long id, Long pedidoId, String serie, String numero, LocalDate fechaEmision,
        LocalDate fechaVencimiento, Long clienteId, Long comercialId, String nifCliente,
        String razonSocialCliente, EstadoFactura estado, List<Pedido.LineaPedido> lineas,
        BigDecimal baseImponible, BigDecimal totalIva, BigDecimal total,
        BigDecimal totalCobrado, BigDecimal pendiente, List<CobroRespuesta> cobros) {

    /** La fecha de hoy decide si una factura pendiente se muestra como VENCIDA. */
    public static FacturaRespuesta desde(Factura factura, LocalDate hoy) {
        Pedido pedido = Pedido.desde(factura.getPedido());
        return new FacturaRespuesta(factura.getId(), pedido.id(), factura.getSerie(),
                factura.getNumero(), factura.getFechaEmision(), factura.getFechaVencimiento(),
                factura.getClienteId(), factura.getComercialId(), factura.getNifCliente(),
                factura.getRazonSocialCliente(), factura.estadoEn(hoy), pedido.lineas(),
                factura.getBaseImponible(), factura.getTotalIva(), factura.getTotal(),
                factura.getTotalCobrado(), factura.getPendiente(),
                factura.getCobros().stream().map(CobroRespuesta::desde).toList());
    }
}
