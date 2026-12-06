package pe.suiteretail.suscripcion;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.empresa.Empresa;
import pe.suiteretail.empresa.EmpresaRepository;
import pe.suiteretail.pago.Pago;
import pe.suiteretail.pago.PagoRepository;
import pe.suiteretail.plan.Plan;
import pe.suiteretail.plan.PlanRepository;
import pe.suiteretail.security.UsuarioAutenticado;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Cobro de suscripciones de la plataforma.
 *
 * <p>Emitir una suscripción hace cuatro cosas en una sola transacción: guarda
 * el comprobante, registra el pago, cambia el plan de la empresa y corre su
 * fecha de vencimiento. Si una falla, no queda ninguna.
 */
@Service
public class SuscripcionService {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal DIAS_POR_MES = BigDecimal.valueOf(30);

    private final SuscripcionRepository suscripciones;
    private final EmpresaRepository empresas;
    private final PlanRepository planes;
    private final PagoRepository pagos;

    public SuscripcionService(SuscripcionRepository suscripciones, EmpresaRepository empresas,
                              PlanRepository planes, PagoRepository pagos) {
        this.suscripciones = suscripciones;
        this.empresas = empresas;
        this.planes = planes;
        this.pagos = pagos;
    }

    @Transactional(readOnly = true)
    public List<SuscripcionDtos.Vista> historial(Long empresaId) {
        buscarEmpresa(empresaId);
        return suscripciones.findByEmpresaIdOrderByFechaCompraDescIdDesc(empresaId).stream()
                .map(SuscripcionDtos.Vista::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public SuscripcionDtos.Ticket ticket(Long id) {
        Suscripcion s = suscripciones.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Suscripción", id));
        Empresa empresa = empresas.findById(s.getEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa", s.getEmpresaId()));
        return new SuscripcionDtos.Ticket(SuscripcionDtos.Vista.de(s),
                                          SuscripcionDtos.Cliente.de(empresa));
    }

    @Transactional
    public SuscripcionDtos.Ticket generar(Long empresaId, SuscripcionDtos.Generar datos) {
        Empresa empresa = buscarEmpresa(empresaId);
        Plan plan = planes.findById(datos.planId())
                .orElseThrow(() -> new ReglaNegocioException("El plan elegido no existe."));

        // Un plan desactivado ya no se vende, pero quien lo tiene puede renovarlo.
        if (!plan.isActivo() && !plan.getId().equals(empresa.getPlanId())) {
            throw new ReglaNegocioException(
                    "El plan «" + plan.getNombre() + "» está desactivado y ya no se ofrece.");
        }

        BigDecimal precioMensual = plan.precioMensual();
        BigDecimal subtotal = subtotal(precioMensual, datos.duracion(), datos.unidad());
        BigDecimal rebaja = rebaja(subtotal, datos.descuento(), datos.tipoDescuento());
        BigDecimal total = subtotal.subtract(rebaja);

        LocalDate hoy = LocalDate.now();
        LocalDate inicio = inicio(empresa.getFechaVencimiento(), hoy);
        LocalDate fin = fin(inicio, datos.duracion(), datos.unidad());
        String nota = datos.nota() == null || datos.nota().isBlank() ? null : datos.nota().trim();
        Long usuario = usuarioActual();

        Suscripcion suscripcion = suscripciones.save(Suscripcion.emitir(
                empresaId, usuario, plan.getId(), plan.getNombre(), precioMensual,
                datos.duracion(), datos.unidad(), datos.descuento(), datos.tipoDescuento(),
                subtotal, total, OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS),
                inicio, fin, datos.metodo(), nota));

        pagos.save(Pago.registrar(empresaId, suscripcion.getId(), usuario, plan.getNombre(), total,
                                  YearMonth.from(hoy).toString(), datos.metodo(), hoy,
                                  nota == null ? SuscripcionDtos.Vista.numero(suscripcion.getId())
                                               : nota));

        empresa.renovar(plan.getId(), fin);

        return new SuscripcionDtos.Ticket(SuscripcionDtos.Vista.de(suscripcion),
                                          SuscripcionDtos.Cliente.de(empresa));
    }

    // ------------------------------------------------------------------
    //  Cálculo. Estático y sin estado para que se lea como una fórmula.
    // ------------------------------------------------------------------

    /** Precio mensual por la duración; los días cuentan como 1/30 de mes. */
    static BigDecimal subtotal(BigDecimal precioMensual, int duracion, String unidad) {
        BigDecimal cantidad = BigDecimal.valueOf(duracion);
        BigDecimal bruto = switch (unidad) {
            case "anios" -> precioMensual.multiply(cantidad).multiply(BigDecimal.valueOf(12));
            case "dias" -> precioMensual.multiply(cantidad).divide(DIAS_POR_MES, 2, RoundingMode.HALF_UP);
            default -> precioMensual.multiply(cantidad);
        };
        return bruto.setScale(2, RoundingMode.HALF_UP);
    }

    /** Lo que se descuenta en soles. Nunca deja el total por debajo de cero. */
    static BigDecimal rebaja(BigDecimal subtotal, BigDecimal descuento, String tipo) {
        if ("porcentaje".equals(tipo)) {
            if (descuento.compareTo(CIEN) > 0) {
                throw new ReglaNegocioException("Un descuento en porcentaje no puede pasar de 100 %.");
            }
            return subtotal.multiply(descuento).divide(CIEN, 2, RoundingMode.HALF_UP);
        }
        if (descuento.compareTo(subtotal) > 0) {
            throw new ReglaNegocioException(
                    "El descuento (S/ " + descuento + ") no puede ser mayor que el subtotal (S/ "
                    + subtotal + ").");
        }
        return descuento.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Las renovaciones se encadenan: si la suscripción actual sigue vigente,
     * la nueva empieza el día en que vence la anterior, para que el cliente
     * no pierda días pagados al renovar por adelantado.
     */
    static LocalDate inicio(LocalDate venceAhora, LocalDate hoy) {
        return venceAhora != null && venceAhora.isAfter(hoy) ? venceAhora : hoy;
    }

    static LocalDate fin(LocalDate inicio, int duracion, String unidad) {
        return switch (unidad) {
            case "anios" -> inicio.plusYears(duracion);
            case "dias" -> inicio.plusDays(duracion);
            default -> inicio.plusMonths(duracion);
        };
    }

    // ------------------------------------------------------------------

    private Empresa buscarEmpresa(Long id) {
        return empresas.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa", id));
    }

    private static Long usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        throw new ReglaNegocioException("No hay sesión para registrar la suscripción.");
    }
}
