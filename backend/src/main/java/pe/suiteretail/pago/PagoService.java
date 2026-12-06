package pe.suiteretail.pago;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.empresa.EmpresaRepository;
import pe.suiteretail.security.UsuarioAutenticado;

import java.time.YearMonth;
import java.util.List;

/**
 * Cobros de la plataforma registrados a mano, y su anulación.
 *
 * <p>Los que nacen de una suscripción los crea {@code SuscripcionService};
 * aquí solo se listan.
 */
@Service
public class PagoService {

    private final PagoRepository pagos;
    private final EmpresaRepository empresas;

    public PagoService(PagoRepository pagos, EmpresaRepository empresas) {
        this.pagos = pagos;
        this.empresas = empresas;
    }

    @Transactional(readOnly = true)
    public List<PagoDtos.Fila> listar(String periodo, Long empresaId) {
        String limpio = periodo == null || periodo.isBlank() ? null : periodo.trim();
        return pagos.listar(limpio, empresaId, null).stream().map(PagoDtos.Fila::de).toList();
    }

    /** Cobrado en el mes en curso, total histórico y cantidad de cobros vigentes. */
    @Transactional(readOnly = true)
    public PagoDtos.Resumen resumen() {
        YearMonth mes = YearMonth.now();
        var fila = pagos.resumen(mes.atDay(1), mes.atEndOfMonth());
        return new PagoDtos.Resumen(fila.getCobradoMes(), fila.getTotalHistorico(),
                                    fila.getRegistros());
    }

    /**
     * Registra un cobro suelto, por ejemplo el mes de un cliente que todavía
     * no renueva. No cambia el plan ni el vencimiento: para eso está la
     * suscripción.
     */
    @Transactional
    public PagoDtos.Fila registrar(PagoDtos.Registrar datos) {
        empresas.findByIdAndEliminadoEnIsNull(datos.empresaId())
                .orElseThrow(() -> new ReglaNegocioException("La empresa elegida no existe."));

        String plan = empresas.rubroYPlanDe(datos.empresaId())
                .map(EmpresaRepository.FilaPlan::getPlan)
                .orElse(null);
        String nota = datos.nota() == null || datos.nota().isBlank() ? null : datos.nota().trim();

        Pago pago = pagos.save(Pago.registrar(datos.empresaId(), null, usuarioActual(), plan,
                                              datos.monto(), datos.periodo(), datos.metodoPago(),
                                              datos.fecha(), nota));
        return fila(pago.getId());
    }

    /**
     * Anula un cobro registrado por error. Deja de sumar, pero no se borra.
     *
     * <p>El pago de una suscripción no se anula suelto: el comprobante ya se
     * emitió y la empresa ya tiene su nuevo vencimiento. Anular solo el pago
     * dejaría ambas cosas contando una historia distinta.
     */
    @Transactional
    public PagoDtos.Fila anular(Long id, PagoDtos.Anular datos) {
        Pago pago = pagos.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago", id));

        if (pago.isAnulado()) {
            throw new ReglaNegocioException("Este pago ya está anulado.");
        }
        if (pago.getSuscripcionId() != null) {
            throw new ReglaNegocioException(
                    "Este pago corresponde a una suscripción y no se anula por separado.");
        }

        pago.anular(datos.motivo().trim());
        pagos.flush();
        return fila(id);
    }

    // ------------------------------------------------------------------

    private PagoDtos.Fila fila(Long id) {
        return pagos.listar(null, null, id).stream()
                .findFirst()
                .map(PagoDtos.Fila::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago", id));
    }

    private static Long usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        throw new ReglaNegocioException("No hay sesión para registrar el pago.");
    }
}
