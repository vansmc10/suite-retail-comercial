import { Injectable, signal } from '@angular/core';

export type TipoAviso = 'exito' | 'error';

export interface Aviso {
  /** Cambia en cada aviso para que la vista sepa que es uno nuevo. */
  id: number;
  tipo: TipoAviso;
  texto: string;
}

/**
 * Avisos breves de confirmación.
 *
 * <p>Existe porque casi todas las pantallas de alta y edición terminan
 * navegando a otro sitio: se guarda, la vista cambia y no queda constancia
 * de que la operación salió bien. Un aviso que sobrevive al cambio de
 * pantalla es la única forma de cerrar ese círculo sin obligar a cada
 * módulo a inventarse el suyo.
 *
 * <p>No sustituye a los mensajes de error de los formularios: esos van
 * junto al campo que falla y se quedan ahí. Esto es para lo que ya pasó.
 */
@Injectable({ providedIn: 'root' })
export class AvisoService {

  /** Tiempo en pantalla. Suficiente para leerlo sin quedarse estorbando. */
  private static readonly DURACION = 4000;

  private readonly _aviso = signal<Aviso | null>(null);
  readonly aviso = this._aviso.asReadonly();

  private contador = 0;
  private temporizador?: ReturnType<typeof setTimeout>;

  exito(texto: string): void {
    this.mostrar('exito', texto);
  }

  error(texto: string): void {
    this.mostrar('error', texto);
  }

  cerrar(): void {
    clearTimeout(this.temporizador);
    this._aviso.set(null);
  }

  private mostrar(tipo: TipoAviso, texto: string): void {
    // Si ya había uno, se reemplaza y el reloj vuelve a empezar: dos avisos
    // apilados compiten por la misma mirada y no se lee ninguno.
    clearTimeout(this.temporizador);
    this._aviso.set({ id: ++this.contador, tipo, texto });
    this.temporizador = setTimeout(() => this._aviso.set(null), AvisoService.DURACION);
  }
}
