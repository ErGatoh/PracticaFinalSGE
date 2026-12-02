package es.erpmeseta.ventas.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "cobros")
public class Cobro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "factura_id", nullable = false)
    private Factura factura;

    @Column(nullable = false)
    private LocalDate fecha;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal importe;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private MetodoPago metodo;

    protected Cobro() {}

    public Cobro(LocalDate fecha, BigDecimal importe, MetodoPago metodo) {
        this.fecha = fecha;
        this.importe = importe;
        this.metodo = metodo;
    }

    void vincularA(Factura factura) {
        this.factura = factura;
    }

    public Long getId() { return id; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getImporte() { return importe; }
    public MetodoPago getMetodo() { return metodo; }
}
