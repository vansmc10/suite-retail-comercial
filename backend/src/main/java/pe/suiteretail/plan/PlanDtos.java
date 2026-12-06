package pe.suiteretail.plan;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Lo que entra y sale de la pantalla de planes. */
public final class PlanDtos {

    private PlanDtos() { }

    /** Una tarjeta del listado. */
    public record Resumen(Long id, String nombre, String slug, BigDecimal precio, String ciclo,
                          BigDecimal precioMensual, String descripcion, Integer maxUsuarios,
                          int orden, boolean activo, long modulos, long empresas) {

        static Resumen de(PlanRepository.FilaPlan f) {
            BigDecimal mensual = f.getPrecio().divide(
                    BigDecimal.valueOf(Plan.mesesDelCiclo(f.getCiclo())), 2,
                    java.math.RoundingMode.HALF_UP);
            return new Resumen(f.getId(), f.getNombre(), f.getSlug(), f.getPrecio(), f.getCiclo(),
                               mensual, f.getDescripcion(), f.getMaxUsuarios(), f.getOrden(),
                               f.getActivo(), f.getModulos(), f.getEmpresas());
        }
    }

    /** El plan con sus módulos, para el formulario. */
    public record Detalle(Long id, String nombre, String slug, BigDecimal precio, String ciclo,
                          String descripcion, Integer maxUsuarios, int orden, boolean activo,
                          List<String> modulos) {

        static Detalle de(Plan p, List<String> modulos) {
            return new Detalle(p.getId(), p.getNombre(), p.getSlug(), p.getPrecio(), p.getCiclo(),
                               p.getDescripcion(), p.getMaxUsuarios(), p.getOrden(),
                               p.isActivo(), modulos);
        }
    }

    public record Modulo(String slug, String nombre, String grupo, boolean nucleo) {
        static Modulo de(PlanRepository.FilaModulo f) {
            return new Modulo(f.getSlug(), f.getNombre(), f.getGrupo(), f.getNucleo());
        }
    }

    public record Guardar(
            @NotBlank(message = "El nombre es obligatorio.")
            @Size(max = 60, message = "El nombre no puede pasar de 60 caracteres.")
            String nombre,

            // Solo se usa al crear: el slug no cambia después.
            @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                     message = "El slug va en minúsculas, sin espacios ni tildes; puede llevar guiones.")
            @Size(max = 40, message = "El slug no puede pasar de 40 caracteres.")
            String slug,

            @NotNull(message = "El precio es obligatorio.")
            @DecimalMin(value = "0.00", message = "El precio no puede ser negativo.")
            @Digits(integer = 8, fraction = 2, message = "El precio admite hasta 2 decimales.")
            BigDecimal precio,

            @NotBlank(message = "Elige el ciclo de cobro.")
            @Pattern(regexp = "mensual|trimestral|semestral|anual",
                     message = "El ciclo debe ser mensual, trimestral, semestral o anual.")
            String ciclo,

            @Size(max = 255, message = "La descripción no puede pasar de 255 caracteres.")
            String descripcion,

            @Min(value = 1, message = "El límite de usuarios es al menos 1. Déjalo vacío para no limitar.")
            Integer maxUsuarios,

            @NotNull(message = "Indica el orden.")
            @Min(value = 0, message = "El orden no puede ser negativo.")
            Integer orden,

            @NotNull(message = "Indica si el plan está activo.")
            Boolean activo,

            @NotEmpty(message = "Un plan tiene que incluir al menos un módulo.")
            List<String> modulos) {
    }

    public record Estado(@NotNull(message = "Indica si queda activo o no.") Boolean activo) { }
}
