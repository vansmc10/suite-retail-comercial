package pe.suiteretail.producto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Lo que entra y sale del módulo de Productos. */
public final class ProductoDtos {
    private ProductoDtos() { }

    /** Una fila del listado. */
    public record Resumen(
            Long id,
            String codigo,
            String codigoBarras,
            String nombre,
            String categoria,
            String unidad,
            /** Código SUNAT de la unidad (catálogo 03). */
            String unidadSunat,
            BigDecimal precioCompra,
            BigDecimal precioVenta,
            BigDecimal stock,
            BigDecimal stockMinimo,
            boolean bajoMinimo,
            /** Afectación de IGV. */
            String tipoAfectacionIgv,
            boolean activo) {
        static Resumen de(ProductoRepository.FilaProducto f) {
            return new Resumen(
                    f.getId(), f.getCodigo(), f.getCodigoBarras(), f.getNombre(),
                    f.getCategoria(), f.getUnidad(), f.getUnidadSunat(),
                    f.getPrecioCompra(), f.getPrecioVenta(),
                    f.getStock(), f.getStockMinimo(), f.getBajoMinimo(),
                    f.getTipoAfectacionIgv(), f.getActivo());
        }
    }

    /** La ficha completa, para el formulario de edición. */
    public record Detalle(
            Long id,
            String codigo,
            String codigoBarras,
            String nombre,
            String descripcion,
            Long categoriaId,
            String categoria,
            Long unidadId,
            String unidad,
            Long proveedorId,
            BigDecimal precioCompra,
            BigDecimal precioVenta,
            BigDecimal stockMinimo,
            String tipoAfectacionIgv,
            boolean activo) {
        static Detalle de(Producto p) {
            return new Detalle(
                    p.getId(), p.getCodigo(), p.getCodigoBarras(), p.getNombre(),
                    p.getDescripcion(),
                    p.getCategoria() == null ? null : p.getCategoria().getId(),
                    p.getCategoria() == null ? null : p.getCategoria().getNombre(),
                    p.getUnidad() == null ? null : p.getUnidad().getId(),
                    p.getUnidad() == null ? null : p.getUnidad().getAbreviatura(),
                    p.getProveedorId(),
                    p.getPrecioCompra(), p.getPrecioVenta(), p.getStockMinimo(),
                    p.getTipoAfectacionIgv(), p.isActivo());
        }
    }

    /** Lo que llega al crear o editar. */
    public record Guardar(
            @NotBlank(message = "El código es obligatorio.")
            @Size(max = 60, message = "El código no puede pasar de 60 caracteres.")
            String codigo,

            @Size(max = 60, message = "El código de barras no puede pasar de 60 caracteres.")
            String codigoBarras,

            @NotBlank(message = "El nombre es obligatorio.")
            @Size(max = 255, message = "El nombre no puede pasar de 255 caracteres.")
            String nombre,

            @Size(max = 255, message = "La descripción no puede pasar de 255 caracteres.")
            String descripcion,

            Long categoriaId,
            Long unidadId,
            Long proveedorId,

            @NotNull(message = "El precio de compra es obligatorio.")
            @DecimalMin(value = "0.00", message = "El precio de compra no puede ser negativo.")
            @Digits(integer = 10, fraction = 2,
                    message = "El precio de compra admite como mucho dos decimales.")
            BigDecimal precioCompra,

            @NotNull(message = "El precio de venta es obligatorio.")
            @DecimalMin(value = "0.00", message = "El precio de venta no puede ser negativo.")
            @Digits(integer = 10, fraction = 2,
                    message = "El precio de venta admite como mucho dos decimales.")
            BigDecimal precioVenta,

            @NotNull(message = "El stock mínimo es obligatorio.")
            @DecimalMin(value = "0.000", message = "El stock mínimo no puede ser negativo.")
            @Digits(integer = 11, fraction = 3,
                    message = "El stock mínimo admite como mucho tres decimales.")
            BigDecimal stockMinimo,

            @NotNull(message = "El tipo de afectación de IGV es obligatorio.")
            @Pattern(regexp = "10|20|30|21",
                     message = "Tipo de afectación de IGV no válido. "
                             + "Valores de SUNAT: 10 gravado, 20 exonerado, "
                             + "30 inafecto, 21 gratuito.")
            String tipoAfectacionIgv,

            Boolean activo) {
    }
}
