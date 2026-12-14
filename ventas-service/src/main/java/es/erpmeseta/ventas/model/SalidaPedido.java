package es.erpmeseta.ventas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * SALIDA que Ventas ha enviado a Inventario para una línea de un pedido.
 * Permite volver a servir tras un fallo a mitad sin repetir las salidas ya aceptadas.
 * Guarda los ids como valores: las líneas no cambian una vez confirmado el pedido.
 */
@Entity
@Table(name = "salidas_pedido", uniqueConstraints = @UniqueConstraint(columnNames = "linea_id"))
public class SalidaPedido {
    public enum Estado {
        /** Inventario respondió que la registró. */
        ACEPTADA,
        /** Se envió, pero no hubo respuesta: hay que consultar a Inventario antes de repetirla. */
        INCIERTA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pedido_id", nullable = false)
    private Long pedidoId;
    @Column(name = "linea_id", nullable = false)
    private Long lineaId;
    @Column(name = "producto_id", nullable = false)
    private Long productoId;
    @Column(nullable = false)
    private int cantidad;
    // Los registros anteriores al acuerdo I2 pueden no tener referencia de línea.
    @Column(name = "referencia_linea", length = 30)
    private String referenciaLinea;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Estado estado;

    protected SalidaPedido() {}

    public SalidaPedido(Long pedidoId, Long lineaId, Long productoId, int cantidad,
                       String referenciaLinea, Estado estado) {
        this.pedidoId = pedidoId;
        this.lineaId = lineaId;
        this.productoId = productoId;
        this.cantidad = cantidad;
        this.referenciaLinea = referenciaLinea;
        this.estado = estado;
    }

    public void marcar(Estado nuevo) {
        this.estado = nuevo;
    }

    public Long getId() { return id; }
    public Long getPedidoId() { return pedidoId; }
    public Long getLineaId() { return lineaId; }
    public Long getProductoId() { return productoId; }
    public int getCantidad() { return cantidad; }
    public String getReferenciaLinea() { return referenciaLinea; }
    public Estado getEstado() { return estado; }
}
