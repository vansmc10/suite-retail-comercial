package pe.suiteretail.venta;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Las líneas de una venta. */
public interface VentaDetalleRepository extends JpaRepository<VentaDetalle, Long> {
    List<VentaDetalle> findByVentaIdOrderByIdAsc(Long ventaId);
}
