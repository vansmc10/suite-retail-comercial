-- Se ejecuta UNA sola vez, cuando el contenedor inicializa un volumen vacío,
-- antes de que arranque la aplicación.
--
-- Aquí va solo lo que es del clúster, no del esquema: el rol con el que se
-- conecta la aplicación. El esquema y los permisos sobre sus tablas los
-- gobierna Flyway (migración V3), que es quien sabe cuándo existen.
--
-- Este rol NO es superusuario y NO es dueño de ninguna tabla. Esas dos cosas
-- son las que hacen que las políticas RLS se apliquen de verdad: un
-- superusuario las ignora siempre, y el dueño las ignora salvo que la tabla
-- declare FORCE ROW LEVEL SECURITY.

CREATE ROLE app_retail LOGIN PASSWORD 'app_dev' NOBYPASSRLS;

COMMENT ON ROLE app_retail IS
    'Rol de la aplicacion: sin superusuario, sin BYPASSRLS, sin objetos propios.';
