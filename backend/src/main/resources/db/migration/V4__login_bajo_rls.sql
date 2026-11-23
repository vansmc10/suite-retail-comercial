-- =============================================================================
--  V4. QUE EL LOGIN FUNCIONE CON RLS APLICÁNDOSE DE VERDAD
--
--  Hasta la V3 la aplicación se conectaba como superusuario y las políticas
--  no se aplicaban, así que dos consultas del login funcionaban por accidente:
--
--    1. Buscar al usuario por correo. Ocurre ANTES de saber a qué empresa
--       pertenece —  es justo lo que se está averiguando— así que no hay
--       contexto de tenant y la política `empresa_id = app_empresa_id()`
--       evalúa a NULL. Resultado: cero filas, login imposible.
--
--    2. Leer el rol del usuario. Los tres roles de sistema (administrador,
--       cajero, almacenero) tienen `empresa_id IS NULL` porque los comparten
--       todas las empresas, y esa misma política los dejaba invisibles para
--       todo el mundo.
--
--  Se resuelven de forma distinta porque son problemas distintos.
-- =============================================================================

-- -----------------------------------------------------------------------------
--  1. La única lectura previa a la autenticación
--
--  SECURITY DEFINER: la función se ejecuta con los privilegios de quien la
--  creó (el dueño del esquema), no de quien la llama. Es, a propósito, el
--  único resquicio por el que se puede leer `users` sin contexto de empresa.
--
--  Está acotada a conciencia: recibe un correo y devuelve como mucho una
--  fila. No admite filtros, no pagina y no se puede usar para recorrer la
--  tabla. `search_path` fijo para que nadie pueda redirigir los nombres de
--  tabla a un esquema propio, que es el ataque clásico contra SECURITY
--  DEFINER.
-- -----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION app_usuario_para_login(p_email text)
RETURNS SETOF users
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT *
      FROM users
     WHERE lower(email) = lower(p_email)
       AND deleted_at IS NULL
     ORDER BY id
     LIMIT 1
$$;

COMMENT ON FUNCTION app_usuario_para_login(text) IS
    'Unica lectura de users previa a la autenticacion. SECURITY DEFINER a '
    'proposito: sin contexto de empresa la RLS no devolveria ninguna fila.';

-- Que no quede al alcance de cualquier rol de la base.
REVOKE ALL   ON FUNCTION app_usuario_para_login(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app_usuario_para_login(text) TO app_retail;

-- -----------------------------------------------------------------------------
--  2. Los roles de sistema deben verse desde cualquier empresa
--
--  Un rol con `empresa_id IS NULL` es catálogo compartido: no contiene datos
--  de nadie, y todas las empresas apuntan a él. Dejarlo fuera no protegía
--  nada y rompía la carga del rol del usuario.
--
--  Importante: esto vale para `roles` y solo para `roles`. En `users` un
--  `empresa_id` nulo identifica al superadministrador del SaaS, que NO debe
--  ser visible para los inquilinos, así que su política se queda como está.
-- -----------------------------------------------------------------------------

DROP POLICY IF EXISTS pol_tenant_roles ON roles;

CREATE POLICY pol_tenant_roles ON roles
    USING      (empresa_id = app_empresa_id()
                OR empresa_id IS NULL
                OR app_es_superadmin())
    -- Crear o modificar roles sigue exigiendo empresa propia: un inquilino
    -- no puede fabricarse un rol de sistema para todos los demás.
    WITH CHECK (empresa_id = app_empresa_id()
                OR app_es_superadmin());
