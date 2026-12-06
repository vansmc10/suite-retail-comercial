package pe.suiteretail.suscripcion;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import pe.suiteretail.PruebaIntegracion;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Los cálculos de la suscripción: subtotales, descuentos y fechas. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SuscripcionCalculoTest extends PruebaIntegracion {
    private static final BigDecimal PRECIO = new BigDecimal("99.90");

    @Test
    @DisplayName("Subtotal según la duración: anual, mensual y por 15 meses")
    void subtotalSegunDuracion() {
        // "anios" cobra 12 meses por cada año: 99.90 × 12 años × 12 = 14385.60
        assertThat(SuscripcionService.subtotal(PRECIO, 12, "anios"))
                .isEqualByComparingTo("14385.60");
        assertThat(SuscripcionService.subtotal(PRECIO, 12, "meses"))
                .isEqualByComparingTo("1198.80");
        assertThat(SuscripcionService.subtotal(PRECIO, 15, "meses"))
                .isEqualByComparingTo("1498.50");
    }

    @Test
    @DisplayName("Rebaja por porcentaje: 10 % y 15 % del subtotal")
    void rebajaPorPorcentaje() {
        assertThat(SuscripcionService.rebaja(new BigDecimal("1388.00"),
                new BigDecimal("10"), "porcentaje"))
                .isEqualByComparingTo("138.80");
        assertThat(SuscripcionService.rebaja(new BigDecimal("1388.00"),
                new BigDecimal("15"), "porcentaje"))
                .isEqualByComparingTo("208.20");
    }

    @Test
    @DisplayName("Un descuento mayor que el subtotal se rechaza")
    void descuentoMayorQueElSubtotal() {
        assertThatThrownBy(() -> SuscripcionService.rebaja(
                new BigDecimal("1388.00"), new BigDecimal("1500.00"), null))
                .isInstanceOf(pe.suiteretail.common.ReglaNegocioException.class);
    }

    @Test
    @DisplayName("El inicio se encadena: hoy si venció, o la fecha futura si aún no")
    void inicioDeLaRenovacion() {
        LocalDate hoy = LocalDate.now();
        assertThat(SuscripcionService.inicio(hoy, hoy)).isEqualTo(hoy);
        assertThat(SuscripcionService.inicio(hoy.plusDays(1), hoy)).isEqualTo(hoy.plusDays(1));
        assertThat(SuscripcionService.inicio(hoy.minusDays(1), hoy)).isEqualTo(hoy);
    }

    @Test
    @DisplayName("El fin suma 12 meses, 5 días o 30 días según la duración")
    void finSegunDuracion() {
        LocalDate hoy = LocalDate.now();
        assertThat(SuscripcionService.fin(hoy, 12, "meses")).isEqualTo(hoy.plusMonths(12));
        assertThat(SuscripcionService.fin(hoy, 5, "dias")).isEqualTo(hoy.plusDays(5));
        assertThat(SuscripcionService.fin(hoy, 30, "dias")).isEqualTo(hoy.plusDays(30));
    }
}
