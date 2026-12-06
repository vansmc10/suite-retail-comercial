# Suite Retail Comercial Integrada

Plataforma web multiempresa (SaaS) de gestión comercial para negocios retail. Esta
versión implementa el **núcleo de inventario**: catálogo de productos y categorías,
ajustes de inventario con kardex, tablero de indicadores, y control de acceso por
roles con los datos de cada empresa aislados.

Proyecto final del curso **Soluciones Web y Aplicaciones Distribuidas** (UPN).

## Arquitectura

```
Angular 21 (navegador)  ──HTTP/JSON + JWT──>  Spring Boot 4 (API REST)  ──JDBC──>  PostgreSQL 16
```

| Carpeta | Contenido |
|---|---|
| [`backend/`](backend/) | API REST en Java 25 con Spring Boot, Spring Data JPA / Hibernate y Flyway |
| [`frontend/`](frontend/) | Interfaz web en Angular |
| [`postman/`](postman/) | Colección de Postman con las pruebas de todos los endpoints |

## Cómo levantarlo

Requisitos: JDK 25, Maven 3.9+, Node.js 20.19+ y Docker Desktop.

```bash
# Terminal 1 — base de datos (desde backend/)
cd backend
docker compose up -d

# Terminal 2 — backend (desde backend/): http://localhost:9080
mvn spring-boot:run

# Terminal 3 — frontend (desde frontend/): http://localhost:4200
cd frontend
npm install
npm start
```

Usuario de demostración: `admin@miminimarket.pe` / `admin123`.

Los detalles de cada parte están en [`backend/README.md`](backend/README.md) y
[`frontend/README.md`](frontend/README.md).

## Usuarios de demostración

| Rol | Correo | Contraseña |
|---|---|---|
| Superadministrador | `superadmin@suiteretail.pe` | `admin123` |
| Administrador | `admin@miminimarket.pe` | `admin123` |
| Cajero | `cajero@miminimarket.pe` | `admin123` |

Son solo para desarrollo.

## Pruebas

- **Integración (backend):** `mvn test` desde `backend/` (necesita Docker).
- **API con Postman:** importa `postman/Suite-Retail-API.postman_collection.json` y
  ejecútala completa con *Run collection*, con el backend levantado.

## Pruebas de extremo a extremo

Desde `frontend/`, con el backend levantado y tras instalar el navegador con
`npx playwright install chromium`, se ejecutan con:

```bash
cd frontend
npx playwright install chromium
npm run e2e
```
