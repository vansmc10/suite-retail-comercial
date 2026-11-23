-- =============================================================================
--  V6. QUE LA UNICIDAD RESPETE LA BAJA LÓGICA
--
--  El problema
--  -----------
--  `uq_productos_empresa_codigo` y `uq_categorias_empresa_nombre` eran
--  restricciones UNIQUE normales: cuentan todas las filas, incluidas las que
--  tienen `deleted_at` puesto.
--
--  Para la aplicación, en cambio, una fila con `deleted_at` no existe: todas
--  sus consultas la filtran. Las dos partes no estaban de acuerdo, y eso se
--  traducía en un fallo concreto:
--
--    1. Se da de baja el producto 'P001'.
--    2. El usuario intenta volver a crearlo con el mismo código.
--    3. El servicio comprueba si existe, filtra por `deleted_at IS NULL`,
--       no encuentra nada y deja pasar el INSERT.
--    4. PostgreSQL lo rechaza por clave duplicada.
--    5. El usuario recibe un 500 con una referencia opaca, en vez de un
--       mensaje que explique qué pasa.
--
--  Lo delata una incoherencia del propio esquema: `uq_productos_barras` sí
--  era un índice parcial con `WHERE deleted_at IS NULL`, y las otras dos no.
--  El criterio correcto estaba escrito tres líneas más abajo.
--
--  La decisión
--  -----------
--  Un código o un nombre dado de baja vuelve a quedar libre. Es lo que espera
--  quien usa el sistema: si borré "Bebidas" por error, quiero poder crearla
--  otra vez sin inventarme "Bebidas2".
--
--  El histórico no sufre: la fila dada de baja sigue ahí con su id, y las
--  ventas y comprobantes que la referencian apuntan al id, no al código.
-- =============================================================================

-- Productos: el código vuelve a estar libre tras la baja.
ALTER TABLE productos DROP CONSTRAINT uq_productos_empresa_codigo;

CREATE UNIQUE INDEX uq_productos_empresa_codigo
    ON productos (empresa_id, codigo)
    WHERE deleted_at IS NULL;

-- Categorías: igual, y además sin distinguir mayúsculas.
-- "Bebidas" y "bebidas" son la misma categoría para cualquier persona que
-- mire la lista, así que la base no debería permitir ambas.
ALTER TABLE categorias DROP CONSTRAINT uq_categorias_empresa_nombre;

CREATE UNIQUE INDEX uq_categorias_empresa_nombre
    ON categorias (empresa_id, lower(nombre))
    WHERE deleted_at IS NULL;

COMMENT ON INDEX uq_productos_empresa_codigo IS
    'Parcial a proposito: un codigo dado de baja vuelve a quedar libre.';
COMMENT ON INDEX uq_categorias_empresa_nombre IS
    'Parcial y sin distinguir mayusculas: "Bebidas" y "bebidas" son la misma.';
