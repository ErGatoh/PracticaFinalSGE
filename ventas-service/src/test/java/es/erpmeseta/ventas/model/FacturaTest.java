package es.erpmeseta.ventas.model;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reglas de la factura sin Spring ni base de datos. Total de ejemplo: 242,00 €. */
class FacturaTest {
    private static final LocalDate EMISION = LocalDate.of(2026, 11, 24);
    private static final LocalDate VENCIMIENTO = LocalDate.of(2026, 12, 24);

    private final Factura factura = facturaDe("0");

    @Test
    void venceALosTreintaDiasYCopiaLosDatosDelPedido() {
        assertThat(factura.getFechaVencimiento()).isEqualTo(VENCIMIENTO);
        assertThat(factura.getTotal()).isEqualByComparingTo("242.00");
        assertThat(factura.getPendiente()).isEqualByComparingTo("242.00");
        assertThat(factura.getClienteId()).isEqualTo(3L);
        assertThat(factura.getComercialId()).isEqualTo(2L);
    }

    @Test
    void pasaAVencidaElDiaSiguienteAlVencimiento() {
        assertThat(factura.estadoEn(VENCIMIENTO)).isEqualTo(EstadoFactura.EMITIDA);
        assertThat(factura.estadoEn(VENCIMIENTO.plusDays(1))).isEqualTo(EstadoFactura.VENCIDA);
    }

    @Test
    void unCobroParcialNoEvitaElVencimientoPeroElTotalSi() {
        LocalDate despues = VENCIMIENTO.plusDays(5);
        cobrar("100.00", EMISION, despues);
        assertThat(factura.estadoEn(despues)).isEqualTo(EstadoFactura.VENCIDA);
        cobrar("142.00", despues, despues);
        assertThat(factura.estadoEn(despues)).isEqualTo(EstadoFactura.COBRADA);
        assertThat(factura.getPendiente()).isEqualByComparingTo("0");
    }

    @Test
    void noAdmiteCobrarMasDeLoPendiente() {
        cobrar("200.00", EMISION, EMISION);
        comprobarError(Tipo.CONFLICTO, () -> cobrar("42.01", EMISION, EMISION));
        assertThat(factura.getCobros()).hasSize(1);
        assertThat(factura.estadoEn(EMISION)).isEqualTo(EstadoFactura.EMITIDA);
    }

    @Test
    void laFechaDelCobroVaDesdeLaEmisionHastaHoy() {
        LocalDate hoy = EMISION.plusDays(3);
        comprobarError(Tipo.DATOS_INVALIDOS, () -> cobrar("10.00", EMISION.minusDays(1), hoy));
        comprobarError(Tipo.DATOS_INVALIDOS, () -> cobrar("10.00", hoy.plusDays(1), hoy));
        cobrar("10.00", EMISION, hoy);
        cobrar("10.00", hoy, hoy);
        assertThat(factura.getTotalCobrado()).isEqualByComparingTo("20.00");
    }

    @Test
    void anulaSinCobrosInclusoVencidaYYaNoSePuedeCobrar() {
        factura.anular();
        assertThat(factura.estadoEn(VENCIMIENTO.plusDays(1))).isEqualTo(EstadoFactura.ANULADA);
        comprobarError(Tipo.CONFLICTO, () -> cobrar("10.00", EMISION, EMISION));
        comprobarError(Tipo.CONFLICTO, factura::anular);
    }

    @Test
    void noAnulaConCobrosParcialesNiTotales() {
        cobrar("10.00", EMISION, EMISION);
        comprobarError(Tipo.CONFLICTO, factura::anular);
        cobrar("232.00", EMISION, EMISION);
        comprobarError(Tipo.CONFLICTO, factura::anular);
        comprobarError(Tipo.CONFLICTO, () -> cobrar("0.01", EMISION, EMISION));
    }

    @Test
    void unaFacturaDeCeroEurosQuedaCobradaSinRegistrarUnPago() {
        Factura gratuita = facturaDe("100");
        assertThat(gratuita.estadoEn(EMISION)).isEqualTo(EstadoFactura.COBRADA);
        assertThat(gratuita.estadoEn(VENCIMIENTO.plusDays(1))).isEqualTo(EstadoFactura.COBRADA);
        assertThat(gratuita.getPendiente()).isZero();
        assertThat(gratuita.getCobros()).isEmpty();
        comprobarError(Tipo.CONFLICTO, () -> gratuita.registrarCobro(
                new Cobro(EMISION, new BigDecimal("0.01"), MetodoPago.TARJETA), EMISION));
    }

    private void cobrar(String importe, LocalDate fecha, LocalDate hoy) {
        factura.registrarCobro(new Cobro(fecha, new BigDecimal(importe), MetodoPago.TARJETA), hoy);
    }

    private void comprobarError(Tipo tipo, org.assertj.core.api.ThrowableAssert.ThrowingCallable accion) {
        assertThatThrownBy(accion).isInstanceOfSatisfying(ErrorVentas.class,
                error -> assertThat(error.getTipo()).isEqualTo(tipo));
    }

    private static Factura facturaDe(String descuento) {
        var linea = new LineaPedidoVenta(2L, "Monitor 24\"", 2, new BigDecimal("100.00"),
                new BigDecimal(descuento), 21);
        var pedido = new PedidoVenta("PV-2026-0001", EMISION, 3L, 2L, "", List.of(linea));
        return new Factura("F-2026-0001", EMISION, pedido, "B00000000", "Academia Tormes");
    }
}
