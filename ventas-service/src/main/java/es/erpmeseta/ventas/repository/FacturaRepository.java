package es.erpmeseta.ventas.repository;

import es.erpmeseta.ventas.model.Factura;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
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
}
