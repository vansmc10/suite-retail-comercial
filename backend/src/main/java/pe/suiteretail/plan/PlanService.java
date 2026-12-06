package pe.suiteretail.plan;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reglas del catálogo de planes.
 *
 * <p>Un plan no se borra: puede haber empresas que lo tienen y suscripciones
 * que lo citan. Se desactiva, y entonces deja de ofrecerse a clientes nuevos
 * sin afectar a los que ya lo tienen.
 */
@Service
public class PlanService {

    private final PlanRepository planes;

    public PlanService(PlanRepository planes) {
        this.planes = planes;
    }

    @Transactional(readOnly = true)
    public List<PlanDtos.Resumen> listar() {
        return planes.listarConCifras().stream().map(PlanDtos.Resumen::de).toList();
    }

    @Transactional(readOnly = true)
    public List<PlanDtos.Modulo> catalogoDeModulos() {
        return planes.catalogoDeModulos().stream().map(PlanDtos.Modulo::de).toList();
    }

    @Transactional(readOnly = true)
    public PlanDtos.Detalle obtener(Long id) {
        Plan plan = buscar(id);
        return PlanDtos.Detalle.de(plan, planes.modulosDe(id));
    }

    @Transactional
    public PlanDtos.Detalle crear(PlanDtos.Guardar datos) {
        if (datos.slug() == null || datos.slug().isBlank()) {
            throw new ReglaNegocioException("El slug es obligatorio al crear un plan.");
        }
        String slug = datos.slug().trim();
        if (planes.existsBySlug(slug)) {
            throw new ReglaNegocioException("Ya hay un plan con el slug «" + slug + "».");
        }

        Plan plan = Plan.nuevo(slug);
        aplicar(plan, datos);
        plan = planes.save(plan);
        grabarModulos(plan.getId(), datos.modulos());

        return PlanDtos.Detalle.de(plan, planes.modulosDe(plan.getId()));
    }

    /** El slug que venga en la petición se ignora: no cambia después de crear. */
    @Transactional
    public PlanDtos.Detalle actualizar(Long id, PlanDtos.Guardar datos) {
        Plan plan = buscar(id);
        aplicar(plan, datos);
        grabarModulos(id, datos.modulos());
        return PlanDtos.Detalle.de(plan, planes.modulosDe(id));
    }

    @Transactional
    public PlanDtos.Detalle cambiarEstado(Long id, boolean activo) {
        Plan plan = buscar(id);
        plan.cambiarEstado(activo);
        return PlanDtos.Detalle.de(plan, planes.modulosDe(id));
    }

    // ------------------------------------------------------------------

    private Plan buscar(Long id) {
        return planes.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan", id));
    }

    private static void aplicar(Plan plan, PlanDtos.Guardar datos) {
        String descripcion = datos.descripcion() == null || datos.descripcion().isBlank()
                ? null : datos.descripcion().trim();
        plan.actualizar(datos.nombre().trim(), datos.precio(), datos.ciclo(), descripcion,
                        datos.maxUsuarios(), datos.orden(), datos.activo());
    }

    /**
     * Reemplaza los módulos del plan.
     *
     * <p>Cada slug tiene que existir: un error de tecleo no puede dejar al
     * plan sin un módulo sin que nadie se entere.
     */
    private void grabarModulos(Long planId, List<String> pedidos) {
        Set<String> conocidos = planes.catalogoDeModulos().stream()
                .map(PlanRepository.FilaModulo::getSlug)
                .collect(Collectors.toSet());

        Set<String> slugs = new LinkedHashSet<>();
        for (String slug : pedidos) {
            if (slug == null || slug.isBlank()) {
                continue;
            }
            if (!conocidos.contains(slug.trim())) {
                throw new ReglaNegocioException("«" + slug + "» no es un módulo del sistema.");
            }
            slugs.add(slug.trim());
        }
        if (slugs.isEmpty()) {
            throw new ReglaNegocioException("Un plan tiene que incluir al menos un módulo.");
        }

        planes.quitarModulos(planId);
        planes.asignarModulos(planId, List.copyOf(slugs));
    }
}
