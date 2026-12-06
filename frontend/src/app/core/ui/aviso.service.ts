import { Injectable, signal } from '@angular/core';

export type TipoAviso = 'exito' | 'error';

export interface Aviso {
  /** Cambia en cada aviso para que la vista sepa que es uno nuevo. */
  id: number;
  tipo: TipoAviso;
  texto: string;
}

/** Avisos breves de confirmación. */
@Injectable({ providedIn: 'root' })
export class AvisoService {
  /** Tiempo en pantalla. */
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
    clearTimeout(this.temporizador);
    this._aviso.set({ id: ++this.contador, tipo, texto });
    this.temporizador = setTimeout(() => this._aviso.set(null), AvisoService.DURACION);
  }
}
