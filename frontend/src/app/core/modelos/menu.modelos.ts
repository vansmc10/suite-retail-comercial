/** Lo que un rol puede hacer sobre un módulo. */
export interface Permisos {
  leer: boolean;
  crear: boolean;
  editar: boolean;
  anular: boolean;
}

/** Un módulo visible en el menú lateral. */
export interface ModuloMenu {
  slug: string;
  nombre: string;
  icono: string;
  ruta: string;
  nucleo: boolean;
  /**
   * Permisos del usuario sobre este módulo. Sirven para no mostrar botones
   * que van a dar 403 — comodidad visual, nunca seguridad: la autorización
   * de verdad la aplica el backend en cada endpoint.
   */
  permisos: Permisos;
}

/** Módulos agrupados por sección, tal como se pintan en el sidebar. */
export interface GrupoMenu {
  grupo: string;
  modulos: ModuloMenu[];
}
