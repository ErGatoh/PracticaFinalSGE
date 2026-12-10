package es.erpmeseta.ventas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import es.erpmeseta.ventas.client.SalidaIncierta;
import es.erpmeseta.ventas.client.SalidasInventario;
import es.erpmeseta.ventas.client.SalidasInventario.Salida;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.LineaPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.model.SalidaPedido;
import es.erpmeseta.ventas.model.SalidaPedido.Estado;
import es.erpmeseta.ventas.repository.SalidaPedidoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** Salidas por línea, fallo a mitad y resultado incierto, con Inventario y el repositorio simulados. */
@ExtendWith(MockitoExtension.class)
class SalidaPedidoServiceTest {
    private static final String PV = "PV-2026-0001";
    private static final Salida MONITORES = new Salida(PV, PV + "-1", 2L, 2);
    private static final Salida TECLADO = new Salida(PV, PV + "-2", 5L, 1);

    @Mock SalidasInventario inventario;
    @Mock SalidaPedidoRepository registros;
    SalidaPedidoService servicio;
    List<SalidaPedido> guardadas;

    @BeforeEach
    void preparar() {
        servicio = new SalidaPedidoService(inventario, registros);
        guardadas = new ArrayList<>();
    }

    @Test
    void registraUnaSalidaPorLineaConLaReferenciaPv() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 5L, 1));
        sinRegistrosPrevios(pedido);
        stock(2L, 6);
        stock(5L, 10);

        servicio.registrarPendientes(pedido);

        verify(inventario).registrarSalida(MONITORES);
        verify(inventario).registrarSalida(TECLADO);
        assertThat(guardadas).extracting(SalidaPedido::getLineaId, SalidaPedido::getEstado)
                .containsExactly(tuple(1L, Estado.ACEPTADA),
                        tuple(2L, Estado.ACEPTADA));
    }

    @Test
    void sinStockNoEnviaNingunaSalida() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 4), linea(2L, 2L, 3));
        sinRegistrosPrevios(pedido);
        stock(2L, 6);

        assertError(() -> servicio.registrarPendientes(pedido), Tipo.CONFLICTO,
                "Stock insuficiente del producto 2: disponible 6, solicitado 7.");
        verify(inventario, never()).registrarSalida(any());
        assertThat(guardadas).isEmpty();
    }

    @Test
    void siInventarioRechazaLaSegundaLineaConservaLaPrimeraYLoExplica() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 5L, 1));
        sinRegistrosPrevios(pedido);
        stock(2L, 6);
        stock(5L, 10);
        doNothing().when(inventario).registrarSalida(MONITORES);
        doThrow(new ErrorVentas(Tipo.CONFLICTO, "Stock insuficiente del producto 5: disponible 0, solicitado 1."))
                .when(inventario).registrarSalida(TECLADO);

        assertError(() -> servicio.registrarPendientes(pedido), Tipo.CONFLICTO,
                "Stock insuficiente del producto 5: disponible 0, solicitado 1. Ya se registró la salida de 1 de 2"
                        + " líneas; al volver a servir no se repetirán.");
        assertThat(guardadas).extracting(SalidaPedido::getLineaId).containsExactly(1L);
    }

    @Test
    void sinRespuestaDeInventarioApuntaLaSalidaComoIncierta() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 5L, 1));
        sinRegistrosPrevios(pedido);
        stock(2L, 6);
        stock(5L, 10);
        doNothing().when(inventario).registrarSalida(MONITORES);
        doThrow(new SalidaIncierta("Inventario no confirmó la salida del producto 5. Inténtalo más tarde."))
                .when(inventario).registrarSalida(TECLADO);

        assertError(() -> servicio.registrarPendientes(pedido), Tipo.DEPENDENCIA_NO_DISPONIBLE,
                "Inventario no confirmó la salida del producto 5. Inténtalo más tarde. Ya se registró la salida"
                        + " de 1 de 2 líneas; al volver a servir no se repetirán.");
        assertThat(guardadas).extracting(SalidaPedido::getLineaId, SalidaPedido::getEstado)
                .containsExactly(tuple(1L, Estado.ACEPTADA),
                        tuple(2L, Estado.INCIERTA));
    }

    @Test
    void alReintentarSoloEnviaLaQueNoLlegoAInventario() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 5L, 1));
        SalidaPedido incierta = registro(2L, 5L, 1, Estado.INCIERTA);
        conRegistros(pedido, registro(1L, 2L, 2, Estado.ACEPTADA), incierta);
        when(inventario.salidaRegistrada(TECLADO)).thenReturn(false);

        servicio.registrarPendientes(pedido);

        verify(inventario, never()).registrarSalida(MONITORES);
        verify(inventario).registrarSalida(TECLADO);
        assertThat(incierta.getEstado()).isEqualTo(Estado.ACEPTADA);
    }

    @Test
    void alReintentarNoRepiteUnaSalidaInciertaQueSiLlego() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 5L, 1));
        SalidaPedido incierta = registro(2L, 5L, 1, Estado.INCIERTA);
        conRegistros(pedido, registro(1L, 2L, 2, Estado.ACEPTADA), incierta);
        when(inventario.salidaRegistrada(TECLADO)).thenReturn(true);

        servicio.registrarPendientes(pedido);

        verify(inventario, never()).registrarSalida(any());
        assertThat(incierta.getEstado()).isEqualTo(Estado.ACEPTADA);
    }

    @Test
    void distingueDosLineasIgualesDelMismoPedido() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2), linea(2L, 2L, 2));
        SalidaPedido incierta = registro(2L, 2L, 2, Estado.INCIERTA);
        conRegistros(pedido, registro(1L, 2L, 2, Estado.ACEPTADA), incierta);
        Salida segundaLinea = new Salida(PV, PV + "-2", 2L, 2);
        when(inventario.salidaRegistrada(segundaLinea)).thenReturn(false);

        servicio.registrarPendientes(pedido);

        verify(inventario, never()).registrarSalida(MONITORES);
        verify(inventario).registrarSalida(segundaLinea);
        assertThat(incierta.getEstado()).isEqualTo(Estado.ACEPTADA);
    }

    @Test
    void noReenviaUnaSalidaAnteriorAlAcuerdoSinReferenciaDeLinea() {
        PedidoVenta pedido = pedido(linea(1L, 2L, 2));
        SalidaPedido anterior = new SalidaPedido(7L, 1L, 2L, 2, null, Estado.INCIERTA);
        conRegistros(pedido, anterior);

        assertError(() -> servicio.registrarPendientes(pedido), Tipo.CONFLICTO,
                "Hay una salida anterior sin referencia de línea. Comprueba el movimiento en Inventario antes de reintentar.");
        verify(inventario, never()).registrarSalida(any());
    }

    @Test
    void sabeSiUnPedidoTieneSalidas() {
        when(registros.existsByPedidoId(7L)).thenReturn(true);

        assertThat(servicio.tieneSalidas(7L)).isTrue();
        assertThat(servicio.tieneSalidas(null)).isFalse();
    }

    private void sinRegistrosPrevios(PedidoVenta pedido) {
        conRegistros(pedido);
    }

    private void conRegistros(PedidoVenta pedido, SalidaPedido... previos) {
        when(registros.findByPedidoId(pedido.getId())).thenReturn(List.of(previos));
        lenient().when(registros.save(any(SalidaPedido.class))).thenAnswer(llamada -> {
            SalidaPedido nueva = llamada.getArgument(0);
            guardadas.add(nueva);
            return nueva;
        });
    }

    private void stock(Long productoId, int disponible) {
        when(inventario.stockDisponible(productoId)).thenReturn(disponible);
    }

    private static SalidaPedido registro(Long lineaId, Long productoId, int cantidad, Estado estado) {
        return new SalidaPedido(7L, lineaId, productoId, cantidad, PV + "-" + lineaId, estado);
    }

    private static LineaPedidoVenta linea(Long id, Long productoId, int cantidad) {
        var linea = new LineaPedidoVenta(productoId, "Producto " + productoId, cantidad,
                new BigDecimal("10.00"), BigDecimal.ZERO, 21);
        ReflectionTestUtils.setField(linea, "id", id);
        return linea;
    }

    private static PedidoVenta pedido(LineaPedidoVenta... lineas) {
        PedidoVenta pedido = new PedidoVenta(PV, LocalDate.of(2026, 12, 10), 3L, 2L, null, List.of(lineas));
        ReflectionTestUtils.setField(pedido, "id", 7L);
        pedido.cambiarEstado(EstadoPedidoVenta.CONFIRMADO);
        return pedido;
    }

    private static void assertError(Runnable accion, Tipo tipo, String mensaje) {
        assertThatThrownBy(accion::run).isInstanceOfSatisfying(ErrorVentas.class, e -> {
            assertThat(e.getTipo()).isEqualTo(tipo);
            assertThat(e.getMessage()).isEqualTo(mensaje);
        });
    }
}
