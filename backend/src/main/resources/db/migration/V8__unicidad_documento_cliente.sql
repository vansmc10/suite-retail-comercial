-- =============================================================================
--  V8 — Un documento de identidad no puede repetirse entre clientes
--
--  Mismo criterio que V7 para proveedores, y por la misma razón: dos fichas
--  del mismo cliente reparten sus ventas entre ambas, y a partir de ahí ni el
--  historial de compras ni el crédito concedido significan nada.
--
--  Índice parcial y no restricción UNIQUE:
--
--    · deleted_at IS NULL — un cliente dado de baja libera su documento. Con
--      un UNIQUE normal, una baja por error lo bloquearía para siempre.
--
--    · numero_documento IS NOT NULL — en el mostrador se vende sin pedir
--      documento constantemente. Esos clientes no compiten entre sí.
--
--  empresa_id va primero: la unicidad es por empresa, y la misma persona
--  puede ser cliente de dos negocios distintos del sistema.
-- =============================================================================

CREATE UNIQUE INDEX uq_clientes_empresa_documento
    ON clientes (empresa_id, numero_documento)
 WHERE deleted_at IS NULL
   AND numero_documento IS NOT NULL;

COMMENT ON INDEX uq_clientes_empresa_documento IS
    'Un documento por cliente vivo dentro de cada empresa. Los clientes dados '
    'de baja liberan su documento, y los que no tienen documento no compiten '
    'entre sí.';
