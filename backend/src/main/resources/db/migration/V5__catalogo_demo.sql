-- =============================================================================
--  V5. CATÁLOGO DE DEMOSTRACIÓN
--
--  Productos de un minimarket real, con sus unidades y su stock repartido en
--  el almacén. Sirve para que el módulo tenga algo que mostrar y, sobre todo,
--  para que las pruebas de aislamiento tengan datos que intentar ver desde
--  otra empresa.
--
--  Las migraciones se ejecutan con el dueño del esquema, que no pasa por RLS;
--  por eso estos INSERT no necesitan fijar `app.empresa_id`.
-- =============================================================================

INSERT INTO categorias (empresa_id, nombre, descripcion, color, icono)
SELECT e.id, c.nombre, c.descripcion, c.color, c.icono
  FROM empresas e,
       (VALUES
           ('Abarrotes',      'Productos secos de despensa',        '#f59e0b', 'package'),
           ('Bebidas',        'Gaseosas, aguas y jugos',            '#3b82f6', 'cup'),
           ('Lácteos',        'Leche, yogur y derivados',           '#60a5fa', 'milk'),
           ('Limpieza',       'Artículos de limpieza del hogar',    '#10b981', 'spray'),
           ('Snacks',         'Galletas, piqueos y golosinas',      '#ef4444', 'cookie'),
           ('Panadería',      'Pan y productos de panadería',       '#d97706', 'bread')
       ) AS c(nombre, descripcion, color, icono)
 WHERE e.ruc = '20512345678';

-- -----------------------------------------------------------------------------
--  Productos
--
--  tipo_afectacion_igv sigue el catálogo 07 de SUNAT y no es un detalle menor:
--  en Perú los alimentos frescos suelen ir exonerados (20) y el resto gravado
--  (10). Ponerlo mal significa emitir comprobantes con el IGV equivocado.
-- -----------------------------------------------------------------------------

INSERT INTO productos (empresa_id, categoria_id, unidad_id, codigo, codigo_barras,
                       nombre, descripcion, precio_compra, precio_venta,
                       stock_minimo, tipo_afectacion_igv)
SELECT e.id,
       (SELECT c.id FROM categorias c
         WHERE c.empresa_id = e.id AND c.nombre = p.categoria),
       (SELECT u.id FROM unidades u
         WHERE u.empresa_id = e.id AND u.abreviatura = p.unidad),
       p.codigo, p.barras, p.nombre, p.descripcion,
       p.compra, p.venta, p.minimo, p.igv
  FROM empresas e,
       (VALUES
         ('P001', '7750670000013', 'Arroz Costeño Extra 5 kg',    'Arroz extra en bolsa de 5 kilos', 'Abarrotes', 'UND', 22.50, 27.90,  10, '10'),
         ('P002', '7750670000020', 'Azúcar rubia a granel',       'Azúcar rubia por kilo',           'Abarrotes', 'KG',   3.40,  4.50,  25, '10'),
         ('P003', '7750670000037', 'Aceite Primor 1 L',           'Aceite vegetal botella 1 litro',  'Abarrotes', 'UND',  8.20, 10.50,  12, '10'),
         ('P004', '7750670000044', 'Fideos Don Vittorio 500 g',   'Spaghetti bolsa 500 gramos',      'Abarrotes', 'UND',  3.10,  4.20,  20, '10'),
         ('P005', '7751271000018', 'Inca Kola 1.5 L',             'Gaseosa botella 1.5 litros',      'Bebidas',   'UND',  5.40,  7.00,  24, '10'),
         ('P006', '7751271000025', 'Coca Cola 1.5 L',             'Gaseosa botella 1.5 litros',      'Bebidas',   'UND',  5.60,  7.20,  24, '10'),
         ('P007', '7751271000032', 'Agua San Luis 2.5 L',         'Agua sin gas bidón 2.5 litros',   'Bebidas',   'UND',  3.00,  4.50,  18, '10'),
         ('P008', '7751158000011', 'Leche Gloria evaporada',      'Tarro de leche evaporada 400 g',  'Lácteos',   'UND',  3.60,  4.80,  30, '10'),
         ('P009', '7751158000028', 'Yogurt Laive fresa 1 L',      'Yogurt bebible sabor fresa',      'Lácteos',   'UND',  6.80,  8.90,   8, '10'),
         ('P010', '7750182000015', 'Detergente Bolívar 780 g',    'Detergente en polvo',             'Limpieza',  'UND',  7.90,  9.90,  10, '10'),
         ('P011', '7750182000022', 'Lejía Clorox 1 L',            'Lejía concentrada',               'Limpieza',  'UND',  4.20,  5.50,  10, '10'),
         ('P012', '7751271000049', 'Galletas Soda Field',         'Paquete de galletas de soda',     'Snacks',    'UND',  1.10,  1.50,  40, '10'),
         ('P013', '7751271000056', 'Chocolate Sublime',           'Chocolate con maní',              'Snacks',    'UND',  1.30,  1.80,  50, '10'),
         ('P014', NULL,            'Pan francés',                 'Pan del día, por unidad',         'Panadería', 'UND',  0.20,  0.35, 100, '20'),
         ('P015', NULL,            'Papa blanca',                 'Papa blanca por kilo',            'Abarrotes', 'KG',   1.80,  2.60,  30, '20')
       ) AS p(codigo, barras, nombre, descripcion, categoria, unidad, compra, venta, minimo, igv)
 WHERE e.ruc = '20512345678';

-- -----------------------------------------------------------------------------
--  Stock inicial en el almacén principal
--
--  El stock no se escribe en productos: vive aquí, una fila por producto y
--  almacén, y el total se lee de vw_stock_producto. Dos productos se dejan a
--  propósito por debajo de su mínimo, para que el listado tenga algo que
--  marcar en rojo y la alerta de reposición se pueda probar de verdad.
-- -----------------------------------------------------------------------------

INSERT INTO almacen_producto (empresa_id, almacen_id, producto_id, stock)
SELECT p.empresa_id, a.id, p.id,
       CASE p.codigo
           WHEN 'P002' THEN 6      -- por debajo del mínimo (25)
           WHEN 'P009' THEN 3      -- por debajo del mínimo (8)
           WHEN 'P014' THEN 120
           WHEN 'P015' THEN 45
           ELSE 40
       END
  FROM productos p
  JOIN almacenes a ON a.empresa_id = p.empresa_id AND a.principal
 WHERE p.empresa_id = (SELECT id FROM empresas WHERE ruc = '20512345678');
