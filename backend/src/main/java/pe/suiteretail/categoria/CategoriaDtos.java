package pe.suiteretail.categoria;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Lo que entra y sale del módulo de Categorías. */
public final class CategoriaDtos {

    private CategoriaDtos() { }

    /**
     * Una fila del listado.
     *
     * <p>Incluye cuántos productos la usan: es el dato que decide si se puede
     * dar de baja, y verlo antes de intentarlo evita un error innecesario.
     */
    public record Resumen(
            Long id,
            String nombre,
            String descripcion,
            String color,
            long productos,
            boolean activo) {

        static Resumen de(CategoriaRepository.FilaCategoria f) {
            return new Resumen(f.getId(), f.getNombre(), f.getDescripcion(),
                               f.getColor(), f.getProductos(), f.getActivo());
        }
    }

    /** La ficha, para el formulario. */
    public record Detalle(
            Long id,
            String nombre,
            String descripcion,
            String color,
            boolean activo) {

        static Detalle de(Categoria c) {
            return new Detalle(c.getId(), c.getNombre(), c.getDescripcion(),
                               c.getColor(), c.isActivo());
        }
    }

    /** Lo que llega al crear o editar. */
    public record Guardar(
            @NotBlank(message = "El nombre es obligatorio.")
            @Size(max = 120, message = "El nombre no puede pasar de 120 caracteres.")
            String nombre,

            @Size(max = 255, message = "La descripción no puede pasar de 255 caracteres.")
            String descripcion,

            // Se valida el formato porque este valor acaba dentro de un
            // atributo de estilo en el navegador. Aceptar texto libre sería
            // dejar que cualquiera inyecte CSS en la pantalla de los demás.
            @Pattern(regexp = "#[0-9a-fA-F]{6}",
                     message = "El color debe ser hexadecimal, por ejemplo #10b981.")
            String color,

            Boolean activo) {
    }
}
