package es.erpmeseta.ventas.model;

import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "facturas")
public class Factura {
    private static final String SERIE = "F";
    private static final int DIAS_VENCIMIENTO = 30;
    private static final BigDecimal CERO_EUROS = new BigDecimal("0.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Una factura por pedido. Las líneas se leen de él: un pedido FACTURADO ya no se edita. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false, unique = true, updatable = false)
    private PedidoVenta pedido;

    @Column(nullable = false, updatable = false, length = 5)
    private String serie;
    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String numero;
    @Column(nullable = false, updatable = false)
    private LocalDate fechaEmision;
    @Column(nullable = false, updatable = false)
    private LocalDate fechaVencimiento;
    @Column(nullable = false, updatable = false)
    private Long clienteId;
    @Column(nullable = false, updatable = false)
    private Long comercialId;
    @Column(nullable = false, updatable = false, length = 20)
    private String nifCliente;
    @Column(nullable = false, updatable = false)
    private String razonSocialCliente;
    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal baseImponible;
    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal totalIva;
    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal total;

    /** Se guarda EMITIDA, COBRADA o ANULADA. VENCIDA depende del día y la calcula estadoEn. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoFactura estado;

    @OneToMany(mappedBy = "factura", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Cobro> cobros = new ArrayList<>();

    protected Factura() {}

    public Factura(String numero, LocalDate fechaEmision, PedidoVenta pedido,
                   String nifCliente, String razonSocialCliente) {
        this.serie = SERIE;
        this.numero = numero;
        this.fechaEmision = fechaEmision;
        this.fechaVencimiento = fechaEmision.plusDays(DIAS_VENCIMIENTO);
        this.pedido = pedido;
        this.clienteId = pedido.getClienteId();
        this.comercialId = pedido.getComercialId();
        this.nifCliente = nifCliente;
        this.razonSocialCliente = razonSocialCliente;
        this.baseImponible = pedido.getBaseImponible();
        this.totalIva = pedido.getTotalIva();
        this.total = pedido.getTotal();
        this.estado = total.signum() == 0 ? EstadoFactura.COBRADA : EstadoFactura.EMITIDA;
    }

    /** Una factura vencida también se puede cobrar. */
    public void registrarCobro(Cobro cobro, LocalDate hoy) {
        if (estadoRegistrado() != EstadoFactura.EMITIDA) {
            throw new ErrorVentas(Tipo.CONFLICTO, "No se puede cobrar una factura " + estadoRegistrado() + ".");
        }
        if (cobro.getFecha().isBefore(fechaEmision) || cobro.getFecha().isAfter(hoy)) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS,
                    "La fecha del cobro debe estar entre la emisión de la factura y hoy.");
        }
        if (cobro.getImporte().compareTo(getPendiente()) > 0) {
            throw new ErrorVentas(Tipo.CONFLICTO, "El cobro de " + cobro.getImporte()
                    + " € supera el importe pendiente de " + getPendiente() + " €.");
        }
        cobro.vincularA(this);
        cobros.add(cobro);
        if (getPendiente().signum() == 0) {
            estado = EstadoFactura.COBRADA;
        }
    }

    /** Conserva el número y el histórico. El pedido sigue FACTURADO. */
    public void anular() {
        if (estadoRegistrado() != EstadoFactura.EMITIDA) {
            throw new ErrorVentas(Tipo.CONFLICTO, "No se puede anular una factura " + estadoRegistrado() + ".");
        }
        if (!cobros.isEmpty()) {
            throw new ErrorVentas(Tipo.CONFLICTO, "No se puede anular una factura con cobros.");
        }
        estado = EstadoFactura.ANULADA;
    }

    /** El día del vencimiento todavía está en plazo. Un cobro parcial no evita el vencimiento. */
    public boolean estaVencida(LocalDate hoy) {
        return estado == EstadoFactura.EMITIDA && hoy.isAfter(fechaVencimiento)
                && getPendiente().signum() > 0;
    }

    public EstadoFactura estadoEn(LocalDate hoy) {
        return estaVencida(hoy) ? EstadoFactura.VENCIDA : estadoRegistrado();
    }

    private EstadoFactura estadoRegistrado() {
        return estado == EstadoFactura.EMITIDA && total.signum() == 0 ? EstadoFactura.COBRADA : estado;
    }

    public BigDecimal getTotalCobrado() {
        return cobros.stream().map(Cobro::getImporte).reduce(CERO_EUROS, BigDecimal::add);
    }

    public BigDecimal getPendiente() {
        return total.subtract(getTotalCobrado());
    }

    public Long getId() { return id; }
    public PedidoVenta getPedido() { return pedido; }
    public String getSerie() { return serie; }
    public String getNumero() { return numero; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public Long getClienteId() { return clienteId; }
    public Long getComercialId() { return comercialId; }
    public String getNifCliente() { return nifCliente; }
    public String getRazonSocialCliente() { return razonSocialCliente; }
    public BigDecimal getBaseImponible() { return baseImponible; }
    public BigDecimal getTotalIva() { return totalIva; }
    public BigDecimal getTotal() { return total; }
    public List<Cobro> getCobros() { return List.copyOf(cobros); }
}
