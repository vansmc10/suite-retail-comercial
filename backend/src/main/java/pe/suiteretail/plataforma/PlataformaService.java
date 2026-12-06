package pe.suiteretail.plataforma;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Arma el tablero de la plataforma. */
@Service
public class PlataformaService {

    /** Cuántos días antes del vencimiento se avisa. */
    private static final int DIAS_DE_AVISO = 7;

    private static final ZoneId ZONA = ZoneId.systemDefault();

    private final PlataformaRepository consultas;

    public PlataformaService(PlataformaRepository consultas) {
        this.consultas = consultas;
    }

    @Transactional(readOnly = true)
    public PlataformaDtos.Tablero tablero() {
        LocalDate hoy = LocalDate.now(ZONA);
        YearMonth mes = YearMonth.from(hoy);

        var cifras = consultas.cifras(hoy, mes.atDay(1), mes.atEndOfMonth());

        return new PlataformaDtos.Tablero(
                cifras.getEmpresas(),
                cifras.getActivas(),
                cifras.getEmpresas() - cifras.getActivas(),
                cifras.getVencidas(),
                cifras.getUsuarios(),
                cifras.getMrr(),
                cifras.getCobradoMes(),
                consultas.porPlan().stream().map(PlataformaDtos.Cantidad::de).toList(),
                consultas.porRubro().stream().map(PlataformaDtos.Cantidad::de).toList(),
                consultas.recientes().stream().map(PlataformaDtos.Reciente::de).toList(),
                consultas.porVencer(hoy, hoy.plusDays(DIAS_DE_AVISO)).stream()
                        .map(PlataformaDtos.PorVencer::de).toList(),
                consultas.topVentas(mes.atDay(1).atStartOfDay(ZONA).toOffsetDateTime()
                                       .truncatedTo(ChronoUnit.MICROS)).stream()
                        .map(PlataformaDtos.Ventas::de).toList());
    }
}
