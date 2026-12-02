package es.erpmeseta.ventas.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NumeracionPedidoRepository {
    private final JdbcTemplate jdbc;

    public NumeracionPedidoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Se ejecuta dentro de la transacción que guarda el documento. Tipo: PV (pedido) o F (factura). */
    public long incrementarYObtener(String tipo, int anio) {
        jdbc.update("""
                INSERT INTO contadores_numeracion (tipo, anio, ultimo_numero)
                VALUES (?, ?, 1)
                ON DUPLICATE KEY UPDATE ultimo_numero = ultimo_numero + 1
                """, tipo, anio);
        return jdbc.queryForObject("""
                SELECT ultimo_numero FROM contadores_numeracion WHERE tipo = ? AND anio = ?
                """, Long.class, tipo, anio);
    }
}
