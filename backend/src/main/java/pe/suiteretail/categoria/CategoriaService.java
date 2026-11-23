package pe.suiteretail.categoria;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.tenant.TenantContext;

/**
 * Reglas del módulo de Categorías.
 *
 * <p>Como en el resto del sistema, no comprueba en ninguna parte que la
 * categoría sea de la empresa del usuario: con RLS activa, un id ajeno no
 * aparece y el resultado es un 404.
 */
@Service
public class CategoriaService {

    /** Color por defecto, el verde de la marca. */
    private static final String COLOR_POR_DEFECTO = "#10b981";

    private final CategoriaRepository categorias;

    public CategoriaService(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    @Transactional(readOnly = true)
    public Page<CategoriaDtos.Resumen> buscar(String texto, Boolean soloActivas, Pageable pagina) {
        String limpio = (texto == null || texto.isBlank()) ? null : texto.trim();
        return categorias.buscar(limpio, soloActivas, pagina).map(CategoriaDtos.Resumen::de);
    }

    @Transactional(readOnly = true)
    public CategoriaDtos.Detalle obtener(Long id) {
        return CategoriaDtos.Detalle.de(buscarViva(id));
    }

    @Transactional
    public CategoriaDtos.Detalle crear(CategoriaDtos.Guardar datos) {
        String nombre = datos.nombre().trim();
        comprobarNombreLibre(nombre, null);

        Categoria categoria = Categoria.nueva(TenantContext.empresaId(), nombre);
        aplicar(categoria, datos);
        return CategoriaDtos.Detalle.de(categorias.save(categoria));
    }

    @Transactional
    public CategoriaDtos.Detalle actualizar(Long id, CategoriaDtos.Guardar datos) {
        Categoria categoria = buscarViva(id);
        comprobarNombreLibre(datos.nombre().trim(), id);

        aplicar(categoria, datos);
        return CategoriaDtos.Detalle.de(categoria);
    }

    /**
     * Da de baja una categoría, si nadie la está usando.
     *
     * <p>A diferencia de un producto, una categoría no es un dato histórico:
     * es una forma de agrupar. Darla de baja mientras hay productos dentro
     * los dejaría apuntando a algo que ya no aparece en ninguna lista, y
     * tendríamos fichas con una categoría fantasma.
     *
     * <p>El mensaje dice cuántos productos son, porque lo primero que se
     * pregunta quien recibe el error es "¿cuántos tengo que mover?".
     */
    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscarViva(id);

        long enUso = categorias.contarProductosQueLaUsan(id);
        if (enUso > 0) {
            throw new ReglaNegocioException(
                    "No se puede dar de baja '" + categoria.getNombre() + "': "
                    + (enUso == 1 ? "hay 1 producto en esta categoría."
                                  : "hay " + enUso + " productos en esta categoría.")
                    + " Cámbialos de categoría primero.");
        }

        categoria.eliminar();
    }

    private void aplicar(Categoria categoria, CategoriaDtos.Guardar datos) {
        String color = (datos.color() == null || datos.color().isBlank())
                ? COLOR_POR_DEFECTO
                : datos.color().toLowerCase();

        categoria.actualizar(
                datos.nombre().trim(),
                recortar(datos.descripcion()),
                color,
                datos.activo() == null || datos.activo());
    }

    private void comprobarNombreLibre(String nombre, Long idExcluido) {
        if (categorias.existeNombre(nombre, idExcluido)) {
            throw new ReglaNegocioException(
                    "Ya existe una categoría llamada '" + nombre + "'.");
        }
    }

    private Categoria buscarViva(Long id) {
        return categorias.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría", id));
    }

    private static String recortar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
