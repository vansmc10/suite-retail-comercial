package pe.suiteretail.producto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.categoria.Categoria;
import pe.suiteretail.categoria.CategoriaRepository;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.tenant.TenantContext;

/**
 * Reglas del módulo de Productos.
 *
 * <p>El servicio no comprueba en ninguna parte que el producto sea de la
 * empresa del usuario. No es un olvido: con RLS activa, un id de otra empresa
 * simplemente no aparece —  la consulta devuelve vacío y el resultado es un
 * 404, que además es la respuesta correcta, porque confirmar "existe pero no
 * es tuyo" ya sería filtrar información.
 */
@Service
public class ProductoService {

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final UnidadRepository unidades;

    public ProductoService(ProductoRepository productos,
                           CategoriaRepository categorias,
                           UnidadRepository unidades) {
        this.productos = productos;
        this.categorias = categorias;
        this.unidades = unidades;
    }

    @Transactional(readOnly = true)
    public Page<ProductoDtos.Resumen> buscar(String texto,
                                             Long categoriaId,
                                             Boolean soloActivos,
                                             Boolean soloBajoMinimo,
                                             Pageable pagina) {
        String limpio = (texto == null || texto.isBlank()) ? null : texto.trim();
        return productos.buscar(limpio, categoriaId, soloActivos, soloBajoMinimo, pagina)
                        .map(ProductoDtos.Resumen::de);
    }

    @Transactional(readOnly = true)
    public ProductoDtos.Detalle obtener(Long id) {
        return ProductoDtos.Detalle.de(buscarVivo(id));
    }

    @Transactional
    public ProductoDtos.Detalle crear(ProductoDtos.Guardar datos) {
        String codigo = datos.codigo().trim();

        if (productos.existeCodigo(codigo, null)) {
            throw new ReglaNegocioException(
                    "Ya existe un producto con el código '" + codigo + "'.");
        }

        Producto producto = Producto.nuevo(
                TenantContext.empresaId(), codigo, datos.nombre().trim());

        aplicar(producto, datos);
        return ProductoDtos.Detalle.de(productos.save(producto));
    }

    @Transactional
    public ProductoDtos.Detalle actualizar(Long id, ProductoDtos.Guardar datos) {
        Producto producto = buscarVivo(id);

        // El código identifica al producto en comprobantes ya emitidos y en el
        // kardex, así que no se cambia desde la edición. Si de verdad hace
        // falta otro código, se crea un producto nuevo y se da de baja este.
        if (!producto.getCodigo().equalsIgnoreCase(datos.codigo().trim())) {
            throw new ReglaNegocioException(
                    "El código de un producto no se puede cambiar. "
                    + "Crea uno nuevo y da de baja el anterior.");
        }

        aplicar(producto, datos);
        return ProductoDtos.Detalle.de(producto);
    }

    @Transactional
    public void eliminar(Long id) {
        buscarVivo(id).eliminar();
    }

    private void aplicar(Producto producto, ProductoDtos.Guardar datos) {
        Categoria categoria = null;
        if (datos.categoriaId() != null) {
            // Si el id es de otra empresa, RLS hace que no se encuentre y el
            // mensaje es el mismo que si no existiera.
            categoria = categorias.findByIdAndEliminadoEnIsNull(datos.categoriaId())
                    .orElseThrow(() -> new ReglaNegocioException(
                            "La categoría indicada no existe."));
        }

        Unidad unidad = null;
        if (datos.unidadId() != null) {
            unidad = unidades.findById(datos.unidadId())
                    .orElseThrow(() -> new ReglaNegocioException(
                            "La unidad de medida indicada no existe."));
        }

        if (datos.codigoBarras() != null && !datos.codigoBarras().isBlank()) {
            // El índice único de la base ya lo impide; esto es para dar un
            // mensaje con sentido en vez de un error de restricción.
            comprobarBarrasLibre(datos.codigoBarras().trim(), producto.getId());
        }

        producto.actualizar(
                datos.nombre().trim(),
                recortar(datos.descripcion()),
                categoria,
                unidad,
                datos.proveedorId(),
                recortar(datos.codigoBarras()),
                datos.precioCompra(),
                datos.precioVenta(),
                datos.stockMinimo(),
                datos.tipoAfectacionIgv(),
                datos.activo() == null || datos.activo());
    }

    private void comprobarBarrasLibre(String codigoBarras, Long idActual) {
        productos.otroConCodigoBarras(codigoBarras, idActual)
                .ifPresent(otro -> {
                    throw new ReglaNegocioException(
                            "El código de barras '" + codigoBarras
                            + "' ya está en el producto '" + otro.getNombre() + "'.");
                });
    }

    private Producto buscarVivo(Long id) {
        return productos.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
    }

    private static String recortar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
