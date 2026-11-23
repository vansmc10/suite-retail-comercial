# Suite Retail Comercial — Backend

API REST de la plataforma multiempresa de gestión comercial para negocios retail.

**Java 25 · Spring Boot 4.1.1 (Spring Web MVC) · Spring Data JPA / Hibernate 7 · PostgreSQL 16 · Flyway**

---

## Requisitos

- JDK 25
- Maven 3.9 o superior
- Docker Desktop (para la base de datos)

## Puesta en marcha

Desde esta carpeta (`backend/`):

```bash
# 1) Base de datos: PostgreSQL en el puerto 5433 y Adminer en http://localhost:8081
docker compose up -d

# 2) Aplicación: Flyway crea el esquema al arrancar
mvn spring-boot:run
```

La API queda en `http://localhost:9080/api` y la documentación interactiva en
`http://localhost:9080/swagger-ui.html`.

### Usuarios de demostración

| Rol | Correo | Contraseña |
|---|---|---|
| Superadministrador | `superadmin@suiteretail.pe` | `admin123` |
| Administrador | `admin@miminimarket.pe` | `admin123` |
| Cajero | `cajero@miminimarket.pe` | `admin123` |

Son solo para desarrollo.

### Comprobar que funciona

```powershell
Invoke-RestMethod -Method Post http://localhost:9080/api/auth/login `
  -ContentType 'application/json' `
  -Body '{"email":"admin@miminimarket.pe","password":"admin123"}'
```

Si la respuesta trae un `token`, el backend está operativo. Para recorrer todos
los endpoints, importa en Postman la colección `../postman/Suite-Retail-API.postman_collection.json`
y ejecútala completa con *Run collection*. También está el script `probar-api.ps1`.

### Pruebas automatizadas

```bash
mvn test
```

Pruebas de integración con JUnit 5, MockMvc y Testcontainers. Cada prueba levanta
un PostgreSQL real con las mismas políticas de aislamiento que la aplicación, por
lo que necesita Docker en ejecución.

---

## Cómo está organizado

Patrón MVC de Spring: el controlador recibe la petición, el modelo son las
entidades JPA y los servicios con las reglas de negocio, y la vista es el JSON
que consume el frontend Angular.

El código se agrupa por módulo funcional. Cada módulo de negocio tiene la misma
estructura: entidad, repositorio, DTOs, servicio y controlador.

```
pe.suiteretail
├── config/       seguridad, DataSource, CORS y auditoría
├── security/     login, emisión y verificación de JWT
├── tenant/       empresa del usuario en cada conexión (aislamiento)
├── permiso/      permisos por rol y módulo
├── modulo/       menú según rubro, plan y permisos
├── common/       manejo de errores (RFC 7807) y clases base
├── empresa/      empresas
├── usuario/      usuarios y roles
├── producto/     catálogo de productos y unidades
├── categoria/    categorías
├── inventario/   movimientos de stock y kardex (único punto que mueve stock)
├── ajuste/       ajustes de inventario: entradas, salidas y conteos
├── kardex/       consulta del historial de movimientos
└── dashboard/    indicadores del inventario
```

Las entidades JPA no salen de la capa de servicio: el controlador siempre
devuelve DTOs.

### Endpoints del núcleo de inventario

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/login` | Inicio de sesión (público) |
| GET | `/api/auth/yo` | Usuario autenticado |
| GET | `/api/me/menu` | Menú según rol y permisos |
| GET · POST | `/api/productos` | Listar (filtros y paginación) · crear |
| GET · PUT · DELETE | `/api/productos/{id}` | Obtener · editar · dar de baja |
| GET | `/api/productos/categorias`, `/api/productos/unidades` | Opciones para formularios |
| GET · POST | `/api/categorias` | Listar · crear |
| GET · PUT · DELETE | `/api/categorias/{id}` | Obtener · editar · dar de baja |
| GET · POST | `/api/ajustes` | Historial · registrar ajuste |
| GET | `/api/kardex`, `/api/kardex/origenes` | Movimientos · orígenes |
| GET | `/api/dashboard` | Indicadores y lista de reposición |

El detalle de parámetros y respuestas está en Swagger UI.

---

## Aislamiento entre empresas

1. **JWT**: el token lleva `empresa_id`. Ese dato nunca se acepta de una cabecera
   ni de un parámetro, solo del token firmado por el servidor.
2. **`TenantDataSource`**: antes de entregar cada conexión del pool ejecuta
   `set_config('app.empresa_id', …)`, y la limpia al devolverla.
3. **Row Level Security en PostgreSQL**: las políticas comparan `empresa_id`
   con esa variable.

Así, `SELECT * FROM productos` sin ningún `WHERE` devuelve solo los productos de la
empresa del token. Sin contexto, las políticas no devuelven nada.

La aplicación se conecta con el usuario `app_retail`, que no es superusuario ni
dueño de las tablas (un superusuario ignoraría las políticas). Se crea con
`initdb/01-rol-aplicacion.sql` y sus permisos se otorgan en `V3`. Flyway usa el
usuario dueño del esquema.

---

## Base de datos

El esquema lo gobierna **Flyway**. Hibernate está en `validate`: la aplicación solo
arranca si las entidades coinciden con las tablas.

```
src/main/resources/db/migration/
├── V1__esquema_inicial.sql            tablas, claves, vistas y políticas RLS
├── V2__datos_iniciales.sql            rubros, módulos, planes, roles y empresa demo
├── V3__rol_aplicacion.sql             permisos del usuario de la aplicación
├── V4__login_bajo_rls.sql             búsqueda acotada para el login
├── V5__catalogo_demo.sql              catálogo de demostración
├── V6__unicidad_con_baja_logica.sql   unicidad que ignora registros dados de baja
├── V7__unicidad_ruc_proveedor.sql
└── V8__unicidad_documento_cliente.sql
```

Para empezar de cero: `docker compose down -v` y luego `docker compose up -d`
(borra los datos locales; Flyway los recrea al arrancar).

---

## Configuración

Todo en `src/main/resources/application.yml`. Lo que cambia por entorno se toma de
variables de entorno:

| Variable / propiedad | Para qué |
|---|---|
| `DB_USUARIO`, `DB_CLAVE` | Usuario de la aplicación en PostgreSQL |
| `DB_MIGRACION_USUARIO`, `DB_MIGRACION_CLAVE` | Usuario dueño del esquema, para Flyway |
| `JWT_SECRETO` | Firma de los tokens, mínimo 32 caracteres. Obligatorio fuera de desarrollo |
| `app.jwt.vigencia` | Duración del token (8 horas) |
| `app.login.max-intentos` / `app.login.bloqueo` | Bloqueo tras intentos fallidos (5 intentos, 15 minutos) |
| `app.cors.origenes` | Orígenes permitidos del frontend (`http://localhost:4200`) |
