package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.dto.EstadisticaKpi;
import es.erpmeseta.ventas.dto.EstadisticaPunto;
import es.erpmeseta.ventas.dto.EstadisticaSerie;
import es.erpmeseta.ventas.dto.EstadisticasRespuesta;
import es.erpmeseta.ventas.dto.VentaComercialRespuesta;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.EstadoFactura;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.repository.FacturaRepository;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EstadisticasService {
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private static final List<EstadoPedidoVenta> ESTADOS_PENDIENTES =
            List.of(EstadoPedidoVenta.BORRADOR, EstadoPedidoVenta.CONFIRMADO);

    private final FacturaRepository facturas;
    private final PedidoVentaRepository pedidos;
    private final Clock reloj;

    public EstadisticasService(FacturaRepository facturas, PedidoVentaRepository pedidos, Clock reloj) {
        this.facturas = facturas;
        this.pedidos = pedidos;
        this.reloj = reloj;
    }

    /** Devuelve KPIs del mes actual y series de los doce meses, con zona Europe/Madrid. */
    @Transactional(readOnly = true)
    public EstadisticasRespuesta generar() {
        YearMonth mesActual = YearMonth.from(LocalDate.now(reloj));
        LocalDate inicioMes = mesActual.atDay(1);
        LocalDate finMes = mesActual.atEndOfMonth();

        var facturasMes = facturas.buscarNoAnuladasEntre(EstadoFactura.ANULADA, inicioMes,
                finMes);
        BigDecimal facturadoMes = facturasMes.stream().map(f -> f.getTotal())
                .reduce(CERO, BigDecimal::add);
        BigDecimal ticketMedio = facturasMes.isEmpty() ? CERO
                : facturadoMes.divide(BigDecimal.valueOf(facturasMes.size()), 2, RoundingMode.HALF_UP);
        long pedidosPendientes = pedidos.countByEstadoIn(ESTADOS_PENDIENTES);

        YearMonth primerMes = mesActual.minusMonths(11);
        LocalDate inicioPeriodo = primerMes.atDay(1);
        var facturasPeriodo = facturas.buscarNoAnuladasEntre(EstadoFactura.ANULADA,
                inicioPeriodo, finMes);
        Map<YearMonth, BigDecimal> ventasAgrupadas = new HashMap<>();
        for (var factura : facturasPeriodo) {
            YearMonth periodo = YearMonth.from(factura.getFechaEmision());
            ventasAgrupadas.merge(periodo, factura.getTotal(), BigDecimal::add);
        }
        List<EstadisticaPunto> ventasPorMes = new ArrayList<>();
        for (int desplazamiento = 0; desplazamiento < 12; desplazamiento++) {
            YearMonth periodo = primerMes.plusMonths(desplazamiento);
            ventasPorMes.add(new EstadisticaPunto(periodo.toString(),
                    ventasAgrupadas.getOrDefault(periodo, CERO)));
        }

        List<EstadisticaPunto> topProductos = facturas.topProductosFacturados(
                        EstadoFactura.ANULADA, inicioMes, finMes, PageRequest.of(0, 5))
                .stream()
                .map(fila -> new EstadisticaPunto(
                        fila[0] + " - " + fila[1], new BigDecimal(fila[2].toString())))
                .toList();

        List<EstadisticaKpi> kpis = List.of(
                new EstadisticaKpi("facturadoMes", "Facturado este mes", facturadoMes, "€"),
                new EstadisticaKpi("pedidosPendientes", "Pedidos pendientes de servir",
                        BigDecimal.valueOf(pedidosPendientes), ""),
                new EstadisticaKpi("ticketMedio", "Ticket medio", ticketMedio, "€"));
        List<EstadisticaSerie> series = List.of(
                new EstadisticaSerie("ventasPorMes", "Ventas por mes", ventasPorMes),
                new EstadisticaSerie("topProductos", "Top 5 productos", topProductos));

        return new EstadisticasRespuesta("ventas", OffsetDateTime.now(reloj), kpis, series);
    }

    /** I9: total mensual por comercial; RRHH es quien aplica la comisión. */
    @Transactional(readOnly = true)
    public List<VentaComercialRespuesta> ventasPorComercial(int mes, int anio) {
        if (mes < 1 || mes > 12 || anio < 2000 || anio > 9999) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS, "Mes o año fuera del intervalo permitido.");
        }
        YearMonth periodo = YearMonth.of(anio, mes);
        return facturas.sumarPorComercial(EstadoFactura.ANULADA, periodo.atDay(1),
                        periodo.atEndOfMonth()).stream()
                .map(fila -> new VentaComercialRespuesta(
                        ((Number) fila[0]).longValue(), (BigDecimal) fila[1]))
                .toList();
    }
}
