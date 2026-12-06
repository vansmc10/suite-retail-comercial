package pe.suiteretail.plataforma;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** El tablero de la plataforma. */
public final class PlataformaDtos {

    private PlataformaDtos() { }

    public record Cantidad(String etiqueta, long cantidad) {
        static Cantidad de(PlataformaRepository.FilaCantidad f) {
            return new Cantidad(f.getEtiqueta(), f.getCantidad());
        }
    }

    public record Reciente(Long id, String nombre, String rubro, String plan, boolean activo,
                           long usuarios, LocalDate alta) {
        static Reciente de(PlataformaRepository.FilaReciente f) {
            return new Reciente(f.getId(), f.getNombre(), f.getRubro(), f.getPlan(), f.getActivo(),
                                f.getUsuarios(), LocalDate.parse(f.getAlta()));
        }
    }

    public record PorVencer(Long id, String nombre, String plan, LocalDate vence, boolean vencida) {
        static PorVencer de(PlataformaRepository.FilaPorVencer f) {
            return new PorVencer(f.getId(), f.getNombre(), f.getPlan(),
                                 LocalDate.parse(f.getVence()), f.getVencida());
        }
    }

    public record Ventas(Long id, String nombre, long ventas, BigDecimal total) {
        static Ventas de(PlataformaRepository.FilaVentas f) {
            return new Ventas(f.getId(), f.getNombre(), f.getVentas(), f.getTotal());
        }
    }

    /**
     * Todo el tablero.
     *
     * @param mrr        lo que la plataforma debería facturar al mes: el precio
     *                   mensual del plan de cada empresa activa
     * @param cobradoMes lo que de verdad entró este mes. Si es mucho menor que
     *                   el MRR, hay clientes que no han pagado; si es mayor,
     *                   alguien pagó varios meses por adelantado
     */
    public record Tablero(
            long empresas,
            long activas,
            long inactivas,
            long vencidas,
            long usuarios,
            BigDecimal mrr,
            BigDecimal cobradoMes,
            List<Cantidad> porPlan,
            List<Cantidad> porRubro,
            List<Reciente> recientes,
            List<PorVencer> porVencer,
            List<Ventas> topVentas) {
    }
}
