package pe.suiteretail.producto;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Unidades de medida.
 *
 * <p>No tiene borrado lógico —  la tabla no lleva {@code deleted_at}— porque
 * una unidad de medida no se elimina: se desactiva. Los comprobantes ya
 * emitidos siguen apuntando a ella.
 */
public interface UnidadRepository extends JpaRepository<Unidad, Long> {

    List<Unidad> findByActivoTrueOrderByNombreAsc();
}
