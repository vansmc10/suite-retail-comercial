package pe.suiteretail.compra;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Las líneas de una compra.
 *
 * <p>Repositorio propio y no una asociación {@code @OneToMany}: las claves
 * foráneas del esquema son compuestas {@code (empresa_id, compra_id)} y
 * mapearlas como asociación exigiría claves embebidas a cambio de nada. Es
 * el mismo criterio del resto del sistema.
 */
public interface CompraDetalleRepository extends JpaRepository<CompraDetalle, Long> {

    List<CompraDetalle> findByCompraIdOrderByIdAsc(Long compraId);
}
