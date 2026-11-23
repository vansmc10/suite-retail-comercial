package pe.suiteretail.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;

/**
 * Auditoría de entidades ({@code created_at} / {@code updated_at}).
 *
 * <p>El proveedor de fecha por defecto de Spring Data
 * ({@code CurrentDateTimeProvider}) devuelve {@link java.time.LocalDateTime},
 * y nuestros campos de auditoría son {@link OffsetDateTime} porque las columnas
 * son {@code timestamptz}. Spring Data no sabe convertir entre esos dos tipos
 * y falla al hacer flush con:
 *
 * <pre>
 * Cannot convert unsupported date type java.time.LocalDateTime to java.time.OffsetDateTime
 * </pre>
 *
 * <p>Por eso declaramos un proveedor propio. Spring Data usa el valor tal cual
 * cuando ya es del tipo del campo destino, así que esto elimina la conversión.
 *
 * <p>Se trunca a microsegundos porque esa es la precisión real de
 * {@code timestamptz} en PostgreSQL: sin truncar, el valor en memoria tendría
 * nanosegundos que la base descarta, y la entidad dejaría de coincidir con la
 * fila recién escrita.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "proveedorFechaAuditoria")
public class AuditoriaConfig {

    @Bean
    public DateTimeProvider proveedorFechaAuditoria() {
        return new DateTimeProvider() {
            @Override
            public Optional<TemporalAccessor> getNow() {
                return Optional.of(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS));
            }
        };
    }
}
