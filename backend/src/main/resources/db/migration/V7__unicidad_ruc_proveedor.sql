-- =============================================================================
--  V7 — Un documento de identidad no puede repetirse entre proveedores
--
--  El esquema inicial no tenía ninguna restricción sobre numero_documento, así
--  que nada impedía cargar dos veces el mismo RUC. Eso no es un duplicado
--  inocente: las compras de un proveedor quedarían repartidas entre dos fichas
--  y ningún informe volvería a cuadrar por proveedor.
--
--  Es un índice parcial, no una restricción UNIQUE, por dos razones:
--
--    · deleted_at IS NULL — si un proveedor se da de baja, su RUC vuelve a
--      quedar libre. Con un UNIQUE normal, dar de baja a alguien por error
--      bloquearía su RUC para siempre. Es el mismo criterio de V6.
--
--    · numero_documento IS NOT NULL — el documento es opcional. Sin esta
--      condición, varios proveedores sin documento chocarían entre sí en
--      algunos motores; dejarlo explícito evita depender de cómo trate cada
--      uno los nulos en un índice único.
--
--  empresa_id va primero porque la unicidad es por empresa: dos negocios
--  distintos pueden comprarle al mismo proveedor, y cada uno tiene su ficha.
-- =============================================================================

CREATE UNIQUE INDEX uq_proveedores_empresa_documento
    ON proveedores (empresa_id, numero_documento)
 WHERE deleted_at IS NULL
   AND numero_documento IS NOT NULL;

COMMENT ON INDEX uq_proveedores_empresa_documento IS
    'Un documento por proveedor vivo dentro de cada empresa. Los proveedores '
    'dados de baja liberan su documento, y los que no tienen documento no '
    'compiten entre sí.';
