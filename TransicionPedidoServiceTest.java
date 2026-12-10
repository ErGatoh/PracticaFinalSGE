package es.erpmeseta.ventas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import es.erpmeseta.ventas.client.CatalogoVentas;
import es.erpmeseta.ventas.client.CatalogoVentas.Cliente;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.repository.PedidoVentaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Reglas de cada transición con el repositorio, CRM e Inventario simulados. */
@ExtendWith(MockitoExtension.class)
class TransicionPedidoServiceTest {
    private static final long ID = 7L;

    @Mock PedidoVentaRepository pedidos;
    @Mock CatalogoVentas catalogo;
    @Mock SalidaPedidoService salidas;
    TransicionPedidoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new TransicionPedidoService(new CambioEstadoPedido(pedidos), catalogo, salidas);
    }

    @Test
    void confirmaUnBorradorConLineasYClienteActivo() {
        PedidoVenta pedido = pedidoEn(EstadoPedidoVenta.BORRADOR, 2);
        when(catalogo.buscarCliente(3L)).thenReturn(Optional.of(new Cliente(true)));

        assertThat(servicio.confirmar(ID).estado()).isEqualTo(EstadoPedidoVenta.CONFIRMADO);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.CONFIRMADO);
        verify(pedidos).flush();
    }

    @Test
    void noConfirmaUnBorradorSinLineas() {
        PedidoVenta pedido = guardar(new PedidoVenta("PV-2026-0001", LocalDate.of(2026, 12, 1),
                3L, 2L, null, List.of()));

        assertConflicto(() -> servicio.confirmar(ID),
                "El pedido PV-2026-0001 necesita al menos una línea para confirmarse.");
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.BORRADOR);
        verifyNoInteractions(catalogo);
    }

    @Test
    void noConfirmaSiElClienteYaNoEstaActivo() {
        PedidoVenta pedido = pedidoEn(EstadoPedidoVenta.BORRADOR, 2);
        when(catalogo.buscarCliente(3L)).thenReturn(Optional.of(new Cliente(false)));

        assertConflicto(() -> servicio.confirmar(ID), "El cliente debe estar ACTIVO para confirmar el pedido.");
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.BORRADOR);
        verify(pedidos, never()).flush();
    }

    @Test
    void noConfirmaSiElClienteNoExiste() {
        pedidoEn(EstadoPedidoVenta.BORRADOR, 2);
        when(catalogo.buscarCliente(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.confirmar(ID))
                .isInstanceOfSatisfying(ErrorVentas.class, e -> assertThat(e.getTipo()).isEqualTo(Tipo.NO_ENCONTRADO));
    }

    @Test
    void noRepiteUnaConfirmacion() {
        pedidoEn(EstadoPedidoVenta.CONFIRMADO, 2);

        assertConflicto(() -> servicio.confirmar(ID), "El pedido PV-2026-0001 ya está CONFIRMADO.");
        verifyNoInteractions(catalogo);
    }

    @Test
    void sirveCuandoSeRegistranTodasLasSalidas() {
        PedidoVenta pedido = pedidoEn(EstadoPedidoVenta.CONFIRMADO, 2);

        assertThat(servicio.servir(ID).estado()).isEqualTo(EstadoPedidoVenta.SERVIDO);
        verify(salidas).registrarPendientes(pedido);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.SERVIDO);
    }

    @Test
    void sinStockDevuelve409YElPedidoSigueConfirmado() {
        PedidoVenta pedido = pedidoEn(EstadoPedidoVenta.CONFIRMADO, 7);
        doThrow(new ErrorVentas(Tipo.CONFLICTO, "Stock insuficiente del producto 2: disponible 6, solicitado 7."))
                .when(salidas).registrarPendientes(pedido);

        assertConflicto(() -> servicio.servir(ID), "Stock insuficiente del producto 2: disponible 6, solicitado 7.");
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.CONFIRMADO);
        verify(pedidos, never()).flush();
    }

    @Test
    void noSirveUnBorradorNiLlamaAInventario() {
        pedidoEn(EstadoPedidoVenta.BORRADOR, 2);

        assertConflicto(() -> servicio.servir(ID), "No se puede servir el pedido PV-2026-0001 en estado BORRADOR.");
        verifyNoInteractions(salidas);
    }

    @Test
    void cancelaDesdeBorradorYDesdeConfirmado() {
        for (EstadoPedidoVenta origen : List.of(EstadoPedidoVenta.BORRADOR, EstadoPedidoVenta.CONFIRMADO)) {
            PedidoVenta pedido = pedidoEn(origen, 2);
            assertThat(servicio.cancelar(ID).estado()).isEqualTo(EstadoPedidoVenta.CANCELADO);
            assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.CANCELADO);
        }
        verify(salidas, never()).registrarPendientes(any());
    }

    @Test
    void noCancelaSiYaHaySalidasEnInventario() {
        PedidoVenta pedido = pedidoEn(EstadoPedidoVenta.CONFIRMADO, 2);
        when(salidas.tieneSalidas(any())).thenReturn(true);

        assertConflicto(() -> servicio.cancelar(ID), "El pedido PV-2026-0001 ya tiene salidas registradas"
                + " en Inventario. Vuelve a servirlo para completarlo.");
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.CONFIRMADO);
    }

    @Test
    void noCancelaDesdeServidoFacturadoNiCancelado() {
        for (EstadoPedidoVenta origen : List.of(EstadoPedidoVenta.SERVIDO, EstadoPedidoVenta.FACTURADO,
                EstadoPedidoVenta.CANCELADO)) {
            PedidoVenta pedido = pedidoEn(origen, 2);
            assertThatThrownBy(() -> servicio.cancelar(ID)).isInstanceOf(ErrorVentas.class);
            assertThat(pedido.getEstado()).isEqualTo(origen);
        }
    }

    @Test
    void pedidoInexistenteDevuelve404() {
        when(pedidos.buscarParaActualizar(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.cancelar(99L))
                .isInstanceOfSatisfying(ErrorVentas.class, e -> {
                    assertThat(e.getTipo()).isEqualTo(Tipo.NO_ENCONTRADO);
                    assertThat(e.getMessage()).isEqualTo("Pedido 99 no encontrado.");
                });
    }

    private PedidoVenta pedidoEn(EstadoPedidoVenta estado, int cantidad) {
        var linea = new LineaPedidoVenta(2L, "Monitor 24\"", cantidad, new BigDecimal("100.00"),
                BigDecimal.ZERO, 21);
        PedidoVenta pedido = new PedidoVenta("PV-2026-0001", LocalDate.of(2026, 12, 1), 3L, 2L,
                null, List.of(linea));
        pedido.cambiarEstado(estado);
        return guardar(pedido);
    }

    private PedidoVenta guardar(PedidoVenta pedido) {
        when(pedidos.buscarParaActualizar(ID)).thenReturn(Optional.of(pedido));
        return pedido;
    }

    private static void assertConflicto(Runnable accion, String mensaje) {
        assertThatThrownBy(accion::run).isInstanceOfSatisfying(ErrorVentas.class, e -> {
            assertThat(e.getTipo()).isEqualTo(Tipo.CONFLICTO);
            assertThat(e.getMessage()).isEqualTo(mensaje);
        });
    }
}
