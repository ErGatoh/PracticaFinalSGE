package es.erpmeseta.ventas.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "pedidos_venta")
public class PedidoVenta {
    private static final BigDecimal CERO_EUROS = new BigDecimal("0.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private long version;
    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String numero;
    @Column(nullable = false, updatable = false)
    private LocalDate fecha;
    @Column(nullable = false)
    private Long clienteId;
    @Column(nullable = false)
    private Long comercialId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoPedidoVenta estado;
    @Column(nullable = false, length = 2000)
    private String observaciones;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal baseImponible;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalIva;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;
    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<LineaPedidoVenta> lineas = new ArrayList<>();

    protected PedidoVenta() {}

    public PedidoVenta(String numero, LocalDate fecha, Long clienteId, Long comercialId,
                      String observaciones, List<LineaPedidoVenta> lineas) {
        this.numero = numero;
        this.fecha = fecha;
        estado = EstadoPedidoVenta.BORRADOR;
        editarBorrador(clienteId, comercialId, observaciones, lineas);
    }

    public boolean esEditable() {
        return estado == EstadoPedidoVenta.BORRADOR;
    }

    public void editarBorrador(Long clienteId, Long comercialId, String observaciones,
                               List<LineaPedidoVenta> nuevasLineas) {
        if (!esEditable()) {
            throw new IllegalStateException("Solo se pueden editar pedidos en BORRADOR.");
        }
        this.clienteId = clienteId;
        this.comercialId = comercialId;
        this.observaciones = Objects.requireNonNullElse(observaciones, "");
        lineas.clear();
        for (LineaPedidoVenta linea : nuevasLineas) {
            linea.vincularA(this);
            lineas.add(linea);
        }
        recalcularTotales();
    }

    public void recalcularTotales() {
        baseImponible = lineas.stream().map(LineaPedidoVenta::getBaseImponible)
                .reduce(CERO_EUROS, BigDecimal::add);
        totalIva = lineas.stream().map(LineaPedidoVenta::getCuotaIva)
                .reduce(CERO_EUROS, BigDecimal::add);
        total = baseImponible.add(totalIva);
    }

    /** El servicio de transiciones valida las reglas y guarda el cambio en su transacción. */
    public void cambiarEstado(EstadoPedidoVenta estado) {
        this.estado = Objects.requireNonNull(estado);
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDate getFecha() { return fecha; }
    public Long getClienteId() { return clienteId; }
    public Long getComercialId() { return comercialId; }
    public EstadoPedidoVenta getEstado() { return estado; }
    public String getObservaciones() { return observaciones; }
    public BigDecimal getBaseImponible() { return baseImponible; }
    public BigDecimal getTotalIva() { return totalIva; }
    public BigDecimal getTotal() { return total; }
    public List<LineaPedidoVenta> getLineas() { return List.copyOf(lineas); }
}
