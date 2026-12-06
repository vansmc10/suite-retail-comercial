import { HttpErrorResponse } from '@angular/common/http';

/** Mensaje para cuando una pantalla no pudo cargar sus datos. */
export function mensajeDeCarga(e: HttpErrorResponse, que: string): string {
  if (e.status === 0) {
    return 'No hay conexión con el servidor. Reintenta en un momento.';
  }
  if (e.status === 403) {
    return `Tu rol no tiene permiso para ver ${que}. Si lo necesitas, pídeselo al administrador.`;
  }
  return `No se pudo cargar ${que}. Reintenta en un momento.`;
}
