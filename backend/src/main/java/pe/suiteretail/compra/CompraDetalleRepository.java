package pe.suiteretail.compra;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Las líneas de una compra. */
public interface CompraDetalleRepository extends JpaRepository<CompraDetalle, Long> {
    List<CompraDetalle> findByCompraIdOrderByIdAsc(Long compraId);
}
