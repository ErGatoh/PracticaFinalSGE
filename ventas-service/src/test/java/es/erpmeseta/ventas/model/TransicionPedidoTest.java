package es.erpmeseta.ventas.model;

import static es.erpmeseta.ventas.model.EstadoPedidoVenta.BORRADOR;
import static es.erpmeseta.ventas.model.EstadoPedidoVenta.CANCELADO;
import static es.erpmeseta.ventas.model.EstadoPedidoVenta.CONFIRMADO;
import static es.erpmeseta.ventas.model.EstadoPedidoVenta.FACTURADO;
import static es.erpmeseta.ventas.model.EstadoPedidoVenta.SERVIDO;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** La tabla de transiciones coincide con docs/uml/estados.puml en los 5 estados. */
class TransicionPedidoTest {
    private static final Map<TransicionPedido, Set<EstadoPedidoVenta>> DIAGRAMA = Map.of(
            TransicionPedido.CONFIRMAR, EnumSet.of(BORRADOR),
            TransicionPedido.SERVIR, EnumSet.of(CONFIRMADO),
            TransicionPedido.CANCELAR, EnumSet.of(BORRADOR, CONFIRMADO),
            TransicionPedido.FACTURAR, EnumSet.of(SERVIDO));

    @Test
    void permiteSoloLasFlechasDelDiagrama() {
        for (TransicionPedido transicion : TransicionPedido.values()) {
            for (EstadoPedidoVenta estado : EstadoPedidoVenta.values()) {
                assertThat(transicion.permiteDesde(estado))
                        .as("%s desde %s", transicion, estado)
                        .isEqualTo(DIAGRAMA.get(transicion).contains(estado));
            }
        }
    }

    @Test
    void cadaTransicionLlevaAlEstadoDelDiagrama() {
        assertThat(TransicionPedido.CONFIRMAR.destino()).isEqualTo(CONFIRMADO);
        assertThat(TransicionPedido.SERVIR.destino()).isEqualTo(SERVIDO);
        assertThat(TransicionPedido.CANCELAR.destino()).isEqualTo(CANCELADO);
        assertThat(TransicionPedido.FACTURAR.destino()).isEqualTo(FACTURADO);
    }

    @Test
    void facturadoYCanceladoSonEstadosFinales() {
        for (TransicionPedido transicion : TransicionPedido.values()) {
            assertThat(transicion.permiteDesde(FACTURADO)).isFalse();
            assertThat(transicion.permiteDesde(CANCELADO)).isFalse();
        }
    }

    @Test
    void explicaElMotivoDelRechazo() {
        assertThat(TransicionPedido.CONFIRMAR.motivoRechazo("PV-2026-0001", CONFIRMADO))
                .isEqualTo("El pedido PV-2026-0001 ya está CONFIRMADO.");
        assertThat(TransicionPedido.CANCELAR.motivoRechazo("PV-2026-0001", SERVIDO))
                .isEqualTo("No se puede cancelar el pedido PV-2026-0001 en estado SERVIDO.");
    }
}
