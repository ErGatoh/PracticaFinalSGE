package es.erpmeseta.ventas.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "lineas_pedido_venta")
public class LineaPedidoVenta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private PedidoVenta pedido;

    @Column(nullable = false)
    private Long productoId;
    @Column(nullable = false, length = 500)
    private String descripcion;
    @Column(nullable = false)
    private int cantidad;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal precioUnitario;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal descuento;
    @Column(nullable = false)
    private int iva;

    protected LineaPedidoVenta() {}

    public LineaPedidoVenta(Long productoId, String descripcion, int cantidad,
                            BigDecimal precioUnitario, BigDecimal descuento, int iva) {
        this.productoId = productoId;
        this.descripcion = descripcion;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
        this.descuento = descuento;
        this.iva = iva;
    }

    void vincularA(PedidoVenta pedido) {
        this.pedido = pedido;
    }

    public BigDecimal getBaseImponible() {
        BigDecimal factor = BigDecimal.ONE.subtract(descuento.movePointLeft(2));
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad)).multiply(factor)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getCuotaIva() {
        return getBaseImponible().multiply(BigDecimal.valueOf(iva).movePointLeft(2))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTotal() {
        return getBaseImponible().add(getCuotaIva());
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public String getDescripcion() { return descripcion; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getDescuento() { return descuento; }
    public int getIva() { return iva; }
}
