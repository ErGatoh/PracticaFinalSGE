package es.erpmeseta.ventas.repository;

import es.erpmeseta.ventas.model.Factura;
import jakarta.persistence.LockModeType;
import es.erpmeseta.ventas.model.EstadoFactura;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FacturaRepository extends JpaRepository<Factura, Long> {
    /** Bloquea la factura para que dos cobros simultáneos no superen juntos el pendiente. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Factura f where f.id = :id")
    Optional<Factura> buscarParaActualizar(@Param("id") Long id);

    List<Factura> findAllByOrderByIdDesc();

    List<Factura> findByClienteIdOrderByIdDesc(Long clienteId);

    @Query("""
            select f from Factura f
            where f.estado <> :excluido
              and (:desde is null or f.fechaEmision >= :desde)
              and (:hasta is null or f.fechaEmision <= :hasta)
            order by f.fechaEmision, f.id
            """)
    List<Factura> buscarParaExportar(@Param("excluido") EstadoFactura excluido,
                                    @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Facturas emitidas en el intervalo inclusivo [desde, hasta], excluyendo las anuladas. */
    @Query("""
            select f from Factura f
            where f.estado <> :excluido
              and f.fechaEmision >= :desde
              and f.fechaEmision <= :hasta
            order by f.fechaEmision, f.id
            """)
    List<Factura> buscarNoAnuladasEntre(@Param("excluido") EstadoFactura excluido,
                                       @Param("desde") LocalDate desde,
                                       @Param("hasta") LocalDate hasta);

    /** Agrupa el total facturado (IVA incluido) por comercial y periodo de emisión. */
    @Query("""
            select f.comercialId, sum(f.total)
            from Factura f
            where f.estado <> :excluido
              and f.fechaEmision >= :desde
              and f.fechaEmision <= :hasta
            group by f.comercialId
            order by f.comercialId
            """)
    List<Object[]> sumarPorComercial(@Param("excluido") EstadoFactura excluido,
                                     @Param("desde") LocalDate desde,
                                     @Param("hasta") LocalDate hasta);

    /** Cinco productos con más unidades facturadas en el periodo; los empates van por productoId. */
    @Query("""
            select linea.productoId, max(linea.descripcion), sum(linea.cantidad)
            from Factura factura
            join factura.pedido pedido
            join pedido.lineas linea
            where factura.estado <> :excluido
              and factura.fechaEmision >= :desde
              and factura.fechaEmision <= :hasta
            group by linea.productoId
            order by sum(linea.cantidad) desc, linea.productoId asc
            """)
    List<Object[]> topProductosFacturados(@Param("excluido") EstadoFactura excluido,
                                          @Param("desde") LocalDate desde,
                                          @Param("hasta") LocalDate hasta,
                                          Pageable pageable);
}
