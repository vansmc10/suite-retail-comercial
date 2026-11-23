package pe.suiteretail.inventario;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

public interface KardexRepository extends JpaRepository<MovimientoKardex, Long> {

    /**
     * Asegura que exista la fila de stock de este producto en este almacén.
     *
     * <p>Primero de los dos pasos del movimiento. Se separa del segundo por
     * una razón concreta que costó descubrir: PostgreSQL valida el
     * {@code CHECK (stock >= 0)} sobre la fila candidata del INSERT
     * <em>antes</em> de resolver el ON CONFLICT. Un
     * {@code INSERT ... VALUES (-5) ON CONFLICT DO UPDATE SET stock = stock - 5}
     * es rechazado aunque el resultado final fuera positivo, porque la fila
     * propuesta lleva -5. Por eso se inserta en cero y el delta se aplica
     * después con un UPDATE.
     */
    @Modifying
    @Query(value = """
            INSERT INTO almacen_producto (empresa_id, almacen_id, producto_id, stock)
            SELECT a.empresa_id, :almacenId, :productoId, 0
              FROM almacenes a
             WHERE a.id = :almacenId
            ON CONFLICT (almacen_id, producto_id) DO NOTHING
            """, nativeQuery = true)
    void asegurarFilaDeStock(@Param("almacenId") Long almacenId,
                             @Param("productoId") Long productoId);

    /**
     * Aplica el delta, solo si el resultado no queda en negativo.
     *
     * <p>Segundo paso. Es un solo UPDATE, así que PostgreSQL bloquea la fila
     * y dos cajeros vendiendo el mismo producto a la vez se serializan sin
     * que haga falta ningún bloqueo en Java.
     *
     * <p><b>La condición de no-negativo va en el WHERE, no en el CHECK.</b>
     * El {@code CHECK (stock >= 0)} de la tabla sigue ahí y sigue siendo la
     * garantía real, pero no se puede usar como mecanismo de control de
     * flujo: en PostgreSQL una restricción violada <em>aborta la transacción
     * entera</em>, y a partir de ese momento cualquier otra consulta falla
     * con «current transaction is aborted». O sea que tras provocarla ya no
     * se puede ni leer el stock para explicar el error. Poniendo la
     * condición aquí, un movimiento que no cabe simplemente no afecta a
     * ninguna fila —  devuelve 0— y la transacción sigue sana.
     *
     * <p>No hay hueco de concurrencia: bajo READ COMMITTED, si el UPDATE se
     * queda esperando un bloqueo de otra transacción, PostgreSQL vuelve a
     * evaluar el WHERE sobre la versión ya confirmada de la fila. La
     * comprobación se hace siempre contra el stock real.
     *
     * @return 1 si se aplicó, 0 si no había fila o el resultado no cabía
     */
    @Modifying
    @Query(value = """
            UPDATE almacen_producto
               SET stock = stock + :delta,
                   updated_at = now()
             WHERE almacen_id = :almacenId
               AND producto_id = :productoId
               AND stock + :delta >= 0
            """, nativeQuery = true)
    int aplicarDelta(@Param("almacenId") Long almacenId,
                     @Param("productoId") Long productoId,
                     @Param("delta") BigDecimal delta);

    /**
     * Stock de un producto en un almacén; vacío si no tiene fila.
     *
     * <p>Devuelve {@link Optional} y no un cero por defecto porque la
     * diferencia importa: «no hay fila» significa que el producto no está en
     * ese almacén —  o que RLS lo deja fuera de alcance— y «hay fila con
     * cero» significa que está y se agotó. Son dos errores distintos y el
     * mensaje que recibe la persona no es el mismo.
     */
    @Query(value = """
            SELECT stock FROM almacen_producto
             WHERE almacen_id = :almacenId
               AND producto_id = :productoId
            """, nativeQuery = true)
    Optional<BigDecimal> stockDe(@Param("almacenId") Long almacenId,
                                 @Param("productoId") Long productoId);

    /**
     * Movimientos, lo más reciente primero.
     *
     * <p>Los cinco filtros son opcionales e independientes. Es la misma
     * consulta para los dos módulos que la usan: Ajustes la llama fijando
     * {@code origen = "ajuste"} y Kardex la deja libre. Una sola consulta
     * evita que dos listados del mismo dato acaben discrepando.
     *
     * <p>{@code hasta} es un límite <b>exclusivo</b>: quien llama le suma un
     * día cuando el usuario elige una fecha, de modo que «hasta el 26»
     * incluya todo el día 26 sin depender de la hora.
     *
     * <p><b>La fecha sale con {@code AT TIME ZONE 'UTC'} a propósito.</b> La
     * columna es {@code timestamptz}, y en una consulta nativa Hibernate
     * tiene que deducir el tipo Java de cada escalar a partir de los metadatos
     * del ResultSet. Para un {@code timestamptz} esa deducción falla y la
     * petición termina en un {@code JpaSystemException} —  un 500 sin más
     * explicación— mientras el resto de la consulta funciona. Convertirla en
     * SQL la entrega como {@code timestamp}, que sí se mapea sin ambigüedad a
     * {@link java.time.LocalDateTime}, y el servicio le vuelve a poner el
     * desplazamiento UTC. El instante es exactamente el mismo: solo se le
     * quita el trabajo de adivinar.
     *
     * <p>Que la fecha salga convertida no afecta al orden: el
     * {@code ORDER BY} que añade Spring Data apunta a {@code m.fecha}, la
     * columna, no al alias.
     */
    @Query(value = """
            SELECT m.id        AS id,
                   (m.fecha AT TIME ZONE 'UTC') AS fecha,
                   m.tipo      AS tipo,
                   m.origen    AS origen,
                   m.referencia AS referencia,
                   m.cantidad  AS cantidad,
                   m.stock_anterior AS stock_anterior,
                   m.stock_nuevo    AS stock_nuevo,
                   p.codigo    AS producto_codigo,
                   p.nombre    AS producto_nombre,
                   u.abreviatura AS unidad,
                   a.nombre    AS almacen,
                   us.nombre   AS usuario
              FROM movimientos_kardex m
              JOIN productos p  ON p.id = m.producto_id
              JOIN almacenes a  ON a.id = m.almacen_id
              LEFT JOIN unidades u ON u.id = p.unidad_id
              LEFT JOIN users us   ON us.id = m.user_id
             WHERE (CAST(:origen AS text) IS NULL OR m.origen = CAST(:origen AS text))
               AND (CAST(:productoId AS bigint) IS NULL OR m.producto_id = :productoId)
               AND (CAST(:almacenId AS bigint) IS NULL OR m.almacen_id = :almacenId)
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR m.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR m.fecha <  CAST(:hasta AS timestamptz))
            """,
            countQuery = """
            SELECT count(*) FROM movimientos_kardex m
             WHERE (CAST(:origen AS text) IS NULL OR m.origen = CAST(:origen AS text))
               AND (CAST(:productoId AS bigint) IS NULL OR m.producto_id = :productoId)
               AND (CAST(:almacenId AS bigint) IS NULL OR m.almacen_id = :almacenId)
               AND (CAST(:desde AS timestamptz) IS NULL
                    OR m.fecha >= CAST(:desde AS timestamptz))
               AND (CAST(:hasta AS timestamptz) IS NULL
                    OR m.fecha <  CAST(:hasta AS timestamptz))
            """,
            nativeQuery = true)
    Page<FilaMovimiento> historial(@Param("origen") String origen,
                                   @Param("productoId") Long productoId,
                                   @Param("almacenId") Long almacenId,
                                   @Param("desde") OffsetDateTime desde,
                                   @Param("hasta") OffsetDateTime hasta,
                                   Pageable pagina);

    /**
     * El almacén principal de la empresa.
     *
     * <p>Mientras no exista el módulo de Almacenes, cada negocio trabaja con
     * uno solo y los movimientos no deberían obligar a elegirlo. Esta
     * consulta se muda a ese módulo cuando llegue.
     */
    @Query(value = """
            SELECT id FROM almacenes
             WHERE principal AND deleted_at IS NULL
             ORDER BY id
             LIMIT 1
            """, nativeQuery = true)
    Long idAlmacenPrincipal();

    interface FilaMovimiento {
        Long getId();
        /** En UTC y sin desplazamiento; lo repone el servicio. Ver {@link KardexRepository#historial}. */
        java.time.LocalDateTime getFecha();
        String getTipo();
        String getOrigen();
        String getReferencia();
        BigDecimal getCantidad();
        BigDecimal getStockAnterior();
        BigDecimal getStockNuevo();
        String getProductoCodigo();
        String getProductoNombre();
        String getUnidad();
        String getAlmacen();
        String getUsuario();
    }
}
