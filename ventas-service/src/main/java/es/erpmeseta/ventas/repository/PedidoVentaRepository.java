package es.erpmeseta.ventas.repository;

import es.erpmeseta.ventas.model.EstadoPedidoVenta;
import es.erpmeseta.ventas.model.PedidoVenta;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PedidoVentaRepository extends JpaRepository<PedidoVenta, Long>,
        JpaSpecificationExecutor<PedidoVenta> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PedidoVenta p where p.id = :id")
    Optional<PedidoVenta> buscarParaActualizar(@Param("id") Long id);

    default List<PedidoVenta> buscarConFiltros(Long clienteId, EstadoPedidoVenta estado,
                                               Long comercialId, LocalDate desde, LocalDate hasta) {
        Specification<PedidoVenta> filtros = (pedido, consulta, criterios) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (clienteId != null) {
                condiciones.add(criterios.equal(pedido.get("clienteId"), clienteId));
            }
            if (estado != null) {
                condiciones.add(criterios.equal(pedido.get("estado"), estado));
            }
            if (comercialId != null) {
                condiciones.add(criterios.equal(pedido.get("comercialId"), comercialId));
            }
            if (desde != null) {
                condiciones.add(criterios.greaterThanOrEqualTo(pedido.get("fecha"), desde));
            }
            if (hasta != null) {
                condiciones.add(criterios.lessThanOrEqualTo(pedido.get("fecha"), hasta));
            }
            return criterios.and(condiciones.toArray(Predicate[]::new));
        };
        return findAll(filtros, Sort.by(Sort.Direction.DESC, "id"));
    }


    /** Pedidos que todavía no se han servido (borrador o confirmados). */
    long countByEstadoIn(List<EstadoPedidoVenta> estados);
}
