# Suite Retail Comercial — Frontend

Interfaz web de la plataforma, desarrollada en **Angular 21** con TypeScript. Consume la
API REST del backend (`../backend`).

## Requisitos

- Node.js 20.19 o superior y npm
- El backend en ejecución en `http://localhost:9080` (ver `../backend/README.md`)

## Puesta en marcha

```bash
npm install     # solo la primera vez
npm start       # http://localhost:4200
```

Ingresa con alguno de los usuarios de demostración, por ejemplo
`admin@miminimarket.pe` / `admin123`.

## Comandos

| Comando | Para qué |
|---|---|
| `npm start` | Servidor de desarrollo con recarga automática |
| `npm run build` | Compilación de producción en `dist/` |
| `npm test` | Pruebas unitarias (Vitest) |

## Configuración

La dirección de la API está en `src/environments/`:

- `environment.ts` (desarrollo): `http://localhost:9080/api`
- `environment.prod.ts` (producción): `/api`, porque frontend y backend se publican bajo el mismo dominio

## Estructura

```
src/app
├── core/
│   ├── api/       un servicio por recurso de la API (ProductoService, AjusteService…)
│   ├── modelos/   interfaces TypeScript equivalentes a los DTO del backend
│   ├── auth/      sesión, authInterceptor (token en cada petición) y authGuard
│   └── ui/        avisos e íconos compartidos
├── layout/        estructura general: menú lateral y cabecera
├── paginas/       login e inicio
└── modulos/       una carpeta por módulo, cargada solo cuando se usa
    ├── dashboard/
    ├── productos/     lista y formulario
    ├── categorias/    lista y formulario
    ├── ajustes/
    └── kardex/
```

El menú se construye a partir de `GET /api/me/menu`: cada usuario ve solo los módulos
que su rol puede usar.
