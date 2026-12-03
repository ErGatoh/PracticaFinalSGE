package es.erpmeseta.ventas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

/** Las dos operaciones internas que usa Facturación (paquete C). */
@ExtendWith(MockitoExtension.class)
class PedidoFacturacionServiceTest {
    @Mock PedidoVentaRepository pedidos;
    PedidoFacturacionService servicio;

    @BeforeEach
    void preparar() {
        servicio = new PedidoFacturacionService(new CambioEstadoPedido(pedidos));
    }

    @Test
    void devuelveElPedidoServidoConLineasEImportes() {
        guardar(pedidoEn(EstadoPedidoVenta.SERVIDO));

        PedidoVenta pedido = servicio.obtenerPedidoServido(5L);

        assertThat(pedido.getLineas()).hasSize(1);
        assertThat(pedido.getBaseImponible()).isEqualByComparingTo("200.00");
        assertThat(pedido.getTotal()).isEqualByComparingTo("242.00");
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.SERVIDO);
    }

    @Test
    void rechazaFacturarUnPedidoConfirmado() {
        guardar(pedidoEn(EstadoPedidoVenta.CONFIRMADO));

        assertThatThrownBy(() -> servicio.obtenerPedidoServido(5L))
                .isInstanceOfSatisfying(ErrorVentas.class, e -> {
                    assertThat(e.getTipo()).isEqualTo(Tipo.CONFLICTO);
                    assertThat(e.getMessage())
                            .isEqualTo("No se puede facturar el pedido PV-2026-0001 en estado CONFIRMADO.");
                });
    }

    @Test
    void pedidoInexistenteDevuelve404() {
        when(pedidos.buscarParaActualizar(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerPedidoServido(5L))
                .isInstanceOfSatisfying(ErrorVentas.class,
                        e -> assertThat(e.getTipo()).isEqualTo(Tipo.NO_ENCONTRADO));
    }

    @Test
    void marcaFacturadoUnPedidoServido() {
        PedidoVenta pedido = guardar(pedidoEn(EstadoPedidoVenta.SERVIDO));

        servicio.marcarFacturado(5L);

        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.FACTURADO);
        verify(pedidos).flush();
    }

    @Test
    void noFacturaDosVeces() {
        PedidoVenta pedido = guardar(pedidoEn(EstadoPedidoVenta.FACTURADO));

        assertThatThrownBy(() -> servicio.marcarFacturado(5L))
                .isInstanceOfSatisfying(ErrorVentas.class,
                        e -> assertThat(e.getMessage()).isEqualTo("El pedido PV-2026-0001 ya está FACTURADO."));
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedidoVenta.FACTURADO);
        verify(pedidos, never()).flush();
    }

    private PedidoVenta pedidoEn(EstadoPedidoVenta estado) {
        var linea = new LineaPedidoVenta(2L, "Monitor 24\"", 2, new BigDecimal("100.00"), BigDecimal.ZERO, 21);
        PedidoVenta pedido = new PedidoVenta("PV-2026-0001", LocalDate.of(2026, 12, 1), 3L, 2L,
                null, List.of(linea));
        pedido.cambiarEstado(estado);
        return pedido;
    }

    private PedidoVenta guardar(PedidoVenta pedido) {
        when(pedidos.buscarParaActualizar(5L)).thenReturn(Optional.of(pedido));
        return pedido;
    }
}
