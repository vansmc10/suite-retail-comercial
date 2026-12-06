import { HttpErrorResponse } from '@angular/common/http';

/** El mensaje de un error al guardar en la consola. */
export function mensajeDeError(e: HttpErrorResponse, porDefecto: string): string {
  if (e.status === 0) return 'No hay conexión con el servidor.';
  if (e.error?.errores) {
    return Object.values(e.error.errores as Record<string, string>).join(' ');
  }
  return e.error?.detail ?? porDefecto;
}
