package es.erpmeseta.ventas.repository;

import es.erpmeseta.ventas.model.SalidaPedido;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalidaPedidoRepository extends JpaRepository<SalidaPedido, Long> {
    List<SalidaPedido> findByPedidoId(Long pedidoId);

    boolean existsByPedidoId(Long pedidoId);
}
