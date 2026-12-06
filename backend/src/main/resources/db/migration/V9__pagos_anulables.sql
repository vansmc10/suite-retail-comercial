-- =============================================================================
--  V9: los pagos de la plataforma se anulan, no se borran.
--
--  Un cobro registrado por error tiene que poder corregirse, pero sin perder
--  el rastro: igual que una venta, se marca como anulado con su motivo y deja
--  de sumar en los indicadores. Nunca se borra la fila.
-- =============================================================================

ALTER TABLE pagos
    ADD COLUMN anulado_at       timestamptz,
    ADD COLUMN motivo_anulacion varchar(255),
    ADD CONSTRAINT ck_pagos_anulacion
        CHECK ((anulado_at IS NULL) = (motivo_anulacion IS NULL));

COMMENT ON COLUMN pagos.anulado_at IS
    'Cuándo se anuló. Nulo = pago vigente, que suma en lo cobrado.';
