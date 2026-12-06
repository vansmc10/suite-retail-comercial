import { Component, computed, inject, signal } from '@angular/core';
import { mensajeDeCarga } from '../../../core/ui/mensajes';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AvisoService } from '../../../core/ui/aviso.service';
import { CategoriaService } from '../../../core/api/categoria.service';
import { MenuService } from '../../../core/api/menu.service';
import { CategoriaResumen } from '../../../core/modelos/categoria.modelos';

/**
 * Listado de categorías.
 *
 * Mismo patrón que Productos: estado en señales, búsqueda con espera y
 * filtrado en el servidor. Un minimarket tendrá diez categorías y un
 * distribuidor doscientas; la pantalla no debería notar la diferencia.
 */
@Component({
  selector: 'app-lista-categorias',
  imports: [FormsModule, RouterLink],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaCategorias {

  private readonly api = inject(CategoriaService);
  private readonly avisos = inject(AvisoService);
  private readonly menu = inject(MenuService);
  private readonly router = inject(Router);

  protected readonly categorias = signal<CategoriaResumen[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly total = signal(0);
  /** Falso mientras no haya un conteo válido (al iniciar o si falla la carga). */
  protected readonly totalConocido = signal(false);

  protected texto = '';

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'categorias')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  /** Cuántos productos hay repartidos entre todas las categorías. */
  protected readonly productosClasificados = computed(() =>
    this.categorias().reduce((suma, c) => suma + c.productos, 0));

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor() {
    this.cargar();
  }

  alEscribir(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.cargar(), 300);
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar({ texto: this.texto, tamano: 100 }).subscribe({
      next: (resultado) => {
        this.categorias.set(resultado.content);
        this.total.set(resultado.totalElements);
        this.totalConocido.set(true);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el listado de categorías'));
        this.totalConocido.set(false);
        this.cargando.set(false);
      },
    });
  }

  limpiar(): void {
    this.texto = '';
    this.cargar();
  }

  editar(categoria: CategoriaResumen): void {
    if (this.permisos().editar) {
      this.router.navigate(['/categorias', categoria.id]);
    }
  }

  /**
   * Da de baja una categoría.
   *
   * No se pregunta "¿seguro?" cuando la categoría tiene productos: el botón
   * ni siquiera aparece, porque el servidor lo va a rechazar de todas formas.
   * Preguntar para después negar es hacerle perder el tiempo a alguien.
   */
  eliminar(categoria: CategoriaResumen, evento: Event): void {
    evento.stopPropagation();

    if (!confirm(`¿Dar de baja "${categoria.nombre}"?`)) {
      return;
    }

    this.api.eliminar(categoria.id).subscribe({
      next: () => {
        this.avisos.exito(`Se dio de baja a «${categoria.nombre}».`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(e.error?.detail ?? 'No se pudo dar de baja la categoría.'),
    });
  }
}
