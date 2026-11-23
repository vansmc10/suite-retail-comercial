-- =============================================================================
--  V3. ROL DE APLICACIÓN SIN PRIVILEGIOS DE SUPERUSUARIO
--
--  Por qué existe esta migración
--  -----------------------------
--  PostgreSQL ignora las políticas RLS para un superusuario, sin excepción y
--  sin que FORCE ROW LEVEL SECURITY cambie nada: FORCE obliga al DUEÑO de la
--  tabla a cumplirlas, pero el superusuario está por encima de ambos.
--
--  En desarrollo la aplicación se conectaba como `retail`, que es el rol que
--  crea la imagen de Docker a partir de POSTGRES_USER y que, por tanto, es
--  superusuario del clúster. Resultado: las 39 políticas estaban creadas y
--  activas, pero no filtraban nada. El aislamiento entre empresas dependía
--  únicamente de que cada consulta del código Java llevara su filtro — que es
--  exactamente lo que la RLS debía dejar de ser necesario.
--
--  Lo peor no era el riesgo en desarrollo, sino el silencio: una consulta sin
--  filtrar por empresa habría funcionado igual en local y habría fallado solo
--  en producción, donde el usuario sí es restringido.
--
--  A partir de aquí:
--    * Flyway sigue conectándose como `retail` (necesita crear y alterar
--      objetos, y es el dueño del esquema).
--    * La aplicación se conecta como `app_retail`, que no es superusuario, no
--      es dueño de ninguna tabla y no tiene BYPASSRLS. Para ese rol las
--      políticas sí se aplican.
--
--  En un despliegue real el rol se crea fuera de la migración, con una
--  contraseña de verdad; el bloque de abajo no lo toca si ya existe.
-- =============================================================================

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_retail') THEN
        -- Contraseña de desarrollo. En producción el rol ya existe con otra.
        CREATE ROLE app_retail LOGIN PASSWORD 'app_dev';
    END IF;
END $$;

-- Sin derecho a crear objetos: solo a leer y escribir filas.
GRANT USAGE ON SCHEMA public TO app_retail;
REVOKE CREATE ON SCHEMA public FROM app_retail;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES    IN SCHEMA public TO app_retail;
GRANT USAGE,  SELECT                 ON ALL SEQUENCES IN SCHEMA public TO app_retail;

-- Lo mismo para lo que creen las migraciones siguientes, sin tener que
-- repetir los GRANT en cada una.
ALTER DEFAULT PRIVILEGES FOR ROLE retail IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO app_retail;
ALTER DEFAULT PRIVILEGES FOR ROLE retail IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO app_retail;

-- La tabla de control de Flyway no le incumbe a la aplicación.
REVOKE ALL ON TABLE flyway_schema_history FROM app_retail;

-- Garantía explícita: este rol no puede saltarse las políticas.
ALTER ROLE app_retail NOBYPASSRLS;

COMMENT ON ROLE app_retail IS
    'Rol de la aplicacion. Sin BYPASSRLS y sin ser dueno de las tablas, '
    'para que las politicas RLS se apliquen de verdad.';
