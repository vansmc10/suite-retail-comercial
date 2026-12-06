package pe.suiteretail.producto;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Unidades de medida. */
public interface UnidadRepository extends JpaRepository<Unidad, Long> {
    List<Unidad> findByActivoTrueOrderByNombreAsc();
}
