package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.repository.NumeracionPedidoRepository;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NumeracionVenta {
    private final NumeracionPedidoRepository contadores;

    public NumeracionVenta(NumeracionPedidoRepository contadores) {
        this.contadores = contadores;
    }

    /** Reserva el número dentro de la misma transacción que guarda el pedido. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String siguientePedido(int anio) {
        return siguiente("PV", anio);
    }

    /** Reserva el número dentro de la misma transacción que guarda la factura. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String siguienteFactura(int anio) {
        return siguiente("F", anio);
    }

    private String siguiente(String tipo, int anio) {
        long numero = contadores.incrementarYObtener(tipo, anio);
        return String.format(Locale.ROOT, "%s-%04d-%04d", tipo, anio, numero);
    }
}
