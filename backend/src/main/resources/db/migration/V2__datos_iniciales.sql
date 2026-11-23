-- =============================================================================
--  Datos iniciales: catálogo del SaaS y empresa de demostración
--  Flyway: V2__datos_iniciales.sql
--
--  Contiene lo mínimo para que el sistema arranque y se pueda entrar:
--  rubros, módulos, su relación por rubro, planes, roles de sistema,
--  una empresa de ejemplo y su usuario administrador.
--
--  Las contraseñas son de desarrollo. Cámbialas antes de cualquier uso real.
-- =============================================================================

-- Las políticas RLS no deben estorbar a la carga inicial.
SELECT set_config('app.superadmin', 'on', false);

-- -----------------------------------------------------------------------------
--  Rubros (14 giros de negocio)
-- -----------------------------------------------------------------------------
INSERT INTO rubros (nombre, slug, icono, color, descripcion) VALUES
  ('Minimarket',             'minimarket',             'shopping-basket', '#10b981', 'Abarrotes y consumo diario'),
  ('Bodega',                 'bodega',                 'store',           '#22c55e', 'Tienda de barrio'),
  ('Kiosco',                 'kiosco',                 'coffee',          '#84cc16', 'Golosinas, bebidas y snacks'),
  ('Supermercado',           'supermercado',           'shopping-cart',   '#0ea5e9', 'Autoservicio con varias líneas'),
  ('Ferretería',             'ferreteria',             'wrench',          '#f59e0b', 'Materiales y herramientas'),
  ('Librería',               'libreria',               'book-open',       '#8b5cf6', 'Útiles escolares y de oficina'),
  ('Juguetería',             'jugueteria',             'puzzle',          '#ec4899', 'Juguetes y entretenimiento'),
  ('Tienda de regalos',      'regalos',                'gift',            '#f43f5e', 'Regalos y detalles'),
  ('Distribuidor',           'distribuidor',           'truck',           '#6366f1', 'Venta mayorista con reparto'),
  ('Importadora',            'importadora',            'ship',            '#0891b2', 'Importación y nacionalización'),
  ('Centro de distribución', 'centro_distribucion',    'warehouse',       '#64748b', 'Logística y almacenes'),
  ('Tienda de electrónicos', 'electronicos',           'smartphone',      '#3b82f6', 'Equipos con serie y garantía'),
  ('Mueblería',              'muebleria',              'sofa',            '#a16207', 'Muebles y pedidos a medida'),
  ('Colchonería',            'colchoneria',            'bed',             '#7c3aed', 'Colchones y descanso');

-- -----------------------------------------------------------------------------
--  Módulos
--  nucleo = true  → visible en todos los rubros, no se puede desactivar
-- -----------------------------------------------------------------------------
INSERT INTO modulos (nombre, slug, icono, ruta, grupo, orden, nucleo) VALUES
  -- Núcleo
  ('Dashboard',              'dashboard',    'layout-dashboard', '/dashboard',    'PRINCIPAL',    10, true),
  ('Punto de Venta',         'pos',          'scan-line',        '/pos',          'VENTAS',       20, true),
  ('Ventas',                 'ventas',       'receipt',          '/ventas',       'VENTAS',       30, true),
  ('Devoluciones',           'devoluciones', 'rotate-ccw',       '/devoluciones', 'VENTAS',       40, true),
  ('Caja',                   'caja',         'wallet',           '/caja',         'VENTAS',       50, true),
  ('Productos',              'productos',    'package',          '/productos',    'INVENTARIO',   60, true),
  ('Categorías',             'categorias',   'tags',             '/categorias',   'INVENTARIO',   70, true),
  ('Compras',                'compras',      'shopping-bag',     '/compras',      'INVENTARIO',   80, true),
  ('Kardex',                 'kardex',       'list-ordered',     '/kardex',       'INVENTARIO',   90, true),
  ('Ajustes de inventario',  'ajustes',      'sliders',          '/ajustes',      'INVENTARIO',  100, true),
  ('Promociones',            'promociones',  'percent',          '/promociones',  'COMERCIAL',   110, true),
  ('Clientes',               'clientes',     'users',            '/clientes',     'COMERCIAL',   120, true),
  ('Proveedores',            'proveedores',  'truck',            '/proveedores',  'COMERCIAL',   130, true),
  ('Reportes',               'reportes',     'bar-chart-3',      '/reportes',     'ANÁLISIS',    140, true),
  ('Facturación electrónica','facturacion',  'file-check',       '/facturacion',  'ADMINISTRACIÓN', 150, true),
  ('Usuarios',               'usuarios',     'user-cog',         '/usuarios',     'ADMINISTRACIÓN', 160, true),
  ('Configuración',          'configuracion','settings',         '/configuracion','ADMINISTRACIÓN', 170, true),
  -- Específicos por rubro
  ('Lotes y vencimientos',   'lotes',        'calendar-clock',   '/lotes',        'INVENTARIO',  200, false),
  ('Almacenes y traslados',  'almacenes',    'warehouse',        '/almacenes',    'INVENTARIO',  210, false),
  ('Unidades y conversiones','unidades',     'ruler',            '/unidades',     'INVENTARIO',  220, false),
  ('Series / IMEI',          'series',       'hash',             '/series',       'INVENTARIO',  230, false),
  ('Garantías',              'garantias',    'shield-check',     '/garantias',    'COMERCIAL',   240, false),
  ('Pedidos a medida',       'pedidos',      'clipboard-list',   '/pedidos',      'COMERCIAL',   250, false),
  ('Rutas de reparto',       'rutas',        'map',              '/rutas',        'LOGÍSTICA',   260, false),
  ('Órdenes de importación', 'importacion',  'ship',             '/importacion',  'LOGÍSTICA',   270, false);

-- -----------------------------------------------------------------------------
--  Qué módulo específico trae cada rubro por defecto
-- -----------------------------------------------------------------------------
INSERT INTO rubro_modulo (rubro_id, modulo_id, activo)
SELECT r.id, m.id, true
  FROM rubros r
  JOIN modulos m ON m.slug = ANY (
        CASE r.slug
            WHEN 'minimarket'          THEN ARRAY['lotes']
            WHEN 'bodega'              THEN ARRAY['lotes']
            WHEN 'kiosco'              THEN ARRAY['lotes']
            WHEN 'supermercado'        THEN ARRAY['lotes','almacenes']
            WHEN 'ferreteria'          THEN ARRAY['almacenes','unidades']
            WHEN 'libreria'            THEN ARRAY['unidades']
            WHEN 'jugueteria'          THEN ARRAY['lotes']
            WHEN 'regalos'             THEN ARRAY[]::varchar[]
            WHEN 'distribuidor'        THEN ARRAY['almacenes','unidades','rutas']
            WHEN 'importadora'         THEN ARRAY['almacenes','unidades','rutas','importacion']
            WHEN 'centro_distribucion' THEN ARRAY['almacenes','unidades','rutas']
            WHEN 'electronicos'        THEN ARRAY['series','garantias']
            WHEN 'muebleria'           THEN ARRAY['almacenes','pedidos']
            WHEN 'colchoneria'         THEN ARRAY['pedidos']
            ELSE ARRAY[]::varchar[]
        END);

-- -----------------------------------------------------------------------------
--  Planes comerciales
-- -----------------------------------------------------------------------------
INSERT INTO planes (nombre, slug, precio, ciclo, descripcion, max_usuarios, orden) VALUES
  ('Básico',       'basico',       49.00,  'mensual', 'Para negocios que empiezan',          3,    10),
  ('Profesional',  'profesional',  99.00,  'mensual', 'Inventario y facturación completos',  10,   20),
  ('Empresarial',  'empresarial',  199.00, 'mensual', 'Multi-almacén y logística',           NULL, 30);

-- El plan Básico incluye solo el núcleo.
INSERT INTO plan_modulo (plan_id, modulo_id)
SELECT p.id, m.id FROM planes p CROSS JOIN modulos m
 WHERE p.slug = 'basico' AND m.nucleo;

-- El Profesional añade lotes, unidades, series, garantías y pedidos.
INSERT INTO plan_modulo (plan_id, modulo_id)
SELECT p.id, m.id FROM planes p CROSS JOIN modulos m
 WHERE p.slug = 'profesional'
   AND (m.nucleo OR m.slug IN ('lotes','unidades','series','garantias','pedidos'));

-- El Empresarial incluye todo.
INSERT INTO plan_modulo (plan_id, modulo_id)
SELECT p.id, m.id FROM planes p CROSS JOIN modulos m
 WHERE p.slug = 'empresarial';

-- -----------------------------------------------------------------------------
--  Roles de sistema (empresa_id NULL = disponibles para todas las empresas)
--  Cada empresa puede crear además sus propios roles.
-- -----------------------------------------------------------------------------
INSERT INTO roles (empresa_id, slug, nombre, descripcion, sistema) VALUES
  (NULL, 'administrador', 'Administrador', 'Acceso total dentro de su empresa', true),
  (NULL, 'cajero',        'Cajero',        'Punto de venta, ventas, caja y clientes', true),
  (NULL, 'almacenero',    'Almacenero',    'Inventario, compras y logística', true);

-- Administrador: todo sobre cada módulo.
INSERT INTO rol_permisos (rol_id, modulo_id, puede_leer, puede_crear, puede_editar, puede_anular)
SELECT r.id, m.id, true, true, true, true
  FROM roles r CROSS JOIN modulos m
 WHERE r.slug = 'administrador' AND r.empresa_id IS NULL;

-- Cajero: vende y cobra, pero NO anula ventas — eso lo decide un administrador.
-- Así ninguna venta desaparece sin la aprobación de un responsable.
INSERT INTO rol_permisos (rol_id, modulo_id, puede_leer, puede_crear, puede_editar, puede_anular)
SELECT r.id, m.id, true,
       m.slug IN ('pos','ventas','caja','clientes','devoluciones','pedidos'),
       m.slug IN ('clientes','pedidos'),
       false
  FROM roles r JOIN modulos m
    ON m.slug IN ('dashboard','pos','ventas','caja','clientes','devoluciones','pedidos','garantias')
 WHERE r.slug = 'cajero' AND r.empresa_id IS NULL;

-- Almacenero: mueve inventario, no toca ventas ni caja.
INSERT INTO rol_permisos (rol_id, modulo_id, puede_leer, puede_crear, puede_editar, puede_anular)
SELECT r.id, m.id, true,
       m.slug <> 'dashboard',
       m.slug <> 'dashboard',
       m.slug IN ('compras','ajustes')
  FROM roles r JOIN modulos m
    ON m.slug IN ('dashboard','productos','categorias','compras','proveedores','kardex',
                  'ajustes','almacenes','lotes','series','unidades','rutas','importacion')
 WHERE r.slug = 'almacenero' AND r.empresa_id IS NULL;

-- -----------------------------------------------------------------------------
--  Superadministrador del SaaS
--  Contraseña: admin123  (BCrypt coste 12)
-- -----------------------------------------------------------------------------
INSERT INTO users (empresa_id, rol_id, nombre, email, password_hash, cargo, superadmin)
VALUES (NULL, NULL, 'Super Administrador', 'superadmin@suiteretail.pe',
        '$2b$12$Llx.mrI.geeoRIkHqO036eclpfUsYydUBeEeqn5lQoZto5jykH9Qe',
        'Superadmin SaaS', true);

-- -----------------------------------------------------------------------------
--  Empresa de demostración
-- -----------------------------------------------------------------------------
INSERT INTO empresas (razon_social, nombre_comercial, ruc, rubro_id, plan_id,
                      direccion, ciudad, telefono, email, igv)
SELECT 'Mi Minimarket S.A.C.', 'Mi Minimarket', '20512345678',
       r.id, p.id,
       'Av. Los Comercios 123', 'Lima', '01 555-1234', 'contacto@miminimarket.pe', 18.00
  FROM rubros r, planes p
 WHERE r.slug = 'minimarket' AND p.slug = 'profesional';

-- Todo negocio necesita al menos un almacén: el stock siempre vive en uno.
INSERT INTO almacenes (empresa_id, nombre, direccion, principal)
SELECT e.id, 'Tienda Principal', e.direccion, true
  FROM empresas e WHERE e.ruc = '20512345678';

-- Usuarios de la empresa demo. Contraseña: admin123
INSERT INTO users (empresa_id, rol_id, nombre, email, password_hash, cargo)
SELECT e.id, r.id, 'Administrador', 'admin@miminimarket.pe',
       '$2b$12$Llx.mrI.geeoRIkHqO036eclpfUsYydUBeEeqn5lQoZto5jykH9Qe', 'Administrador'
  FROM empresas e, roles r
 WHERE e.ruc = '20512345678' AND r.slug = 'administrador' AND r.empresa_id IS NULL;

INSERT INTO users (empresa_id, rol_id, nombre, email, password_hash, cargo)
SELECT e.id, r.id, 'Cajero Demo', 'cajero@miminimarket.pe',
       '$2b$12$Llx.mrI.geeoRIkHqO036eclpfUsYydUBeEeqn5lQoZto5jykH9Qe', 'Cajero'
  FROM empresas e, roles r
 WHERE e.ruc = '20512345678' AND r.slug = 'cajero' AND r.empresa_id IS NULL;

-- Unidades de medida con su código SUNAT (catálogo 03).
INSERT INTO unidades (empresa_id, nombre, abreviatura, codigo_sunat)
SELECT e.id, u.nombre, u.abrev, u.sunat
  FROM empresas e,
       (VALUES ('Unidad','UND','NIU'),
               ('Kilogramo','KG','KGM'),
               ('Litro','L','LTR'),
               ('Metro','M','MTR'),
               ('Caja','CJA','BX'),
               ('Docena','DOC','DZN')) AS u(nombre, abrev, sunat)
 WHERE e.ruc = '20512345678';

-- Correlativos iniciales de la empresa demo.
INSERT INTO correlativos (empresa_id, tipo, serie, ultimo, longitud)
SELECT e.id, c.tipo, c.serie, 0, c.longitud
  FROM empresas e,
       (VALUES ('venta','B001',8),
               ('venta','F001',8),
               ('compra','C001',8),
               ('devolucion','',8),
               ('nota_credito','BC01',8),
               ('nota_credito','FC01',8),
               ('pedido','',5),
               ('traslado','',5),
               ('ruta','',5),
               ('orden_importacion','',5)) AS c(tipo, serie, longitud)
 WHERE e.ruc = '20512345678';

-- Configuración de facturación: creada pero desactivada, sin credenciales.
INSERT INTO facturacion_configs (empresa_id, habilitada, proveedor, entorno,
                                 ruc, razon_social, nombre_comercial, direccion_fiscal)
SELECT e.id, false, 'ninguno', 'beta',
       e.ruc, e.razon_social, e.nombre_comercial, e.direccion
  FROM empresas e WHERE e.ruc = '20512345678';

SELECT set_config('app.superadmin', 'off', false);
