import { HttpErrorResponse } from '@angular/common/http';

/**
 * Mensaje para cuando una pantalla no pudo cargar sus datos.
 *
 * Distingue las tres causas que el usuario puede resolver de forma distinta:
 * sin conexión (reintentar más tarde), sin permiso (hablar con el
 * administrador) y cualquier otro fallo del servidor.
 *
 * @param que lo que se intentaba cargar, por ejemplo "el listado" o "el kardex"
 */
export function mensajeDeCarga(e: HttpErrorResponse, que: string): string {
  if (e.status === 0) {
    return 'No hay conexión con el servidor. Reintenta en un momento.';
  }
  if (e.status === 403) {
    return `Tu rol no tiene permiso para ver ${que}. Si lo necesitas, pídeselo al administrador.`;
  }
  return `No se pudo cargar ${que}. Reintenta en un momento.`;
}
