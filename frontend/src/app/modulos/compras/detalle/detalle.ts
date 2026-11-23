import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { CompraService } from '../../../core/api/compra.service';
import { MenuService } from '../../../core/api/menu.service';
import { AuthService } from '../../../core/auth/auth.service';
import { AvisoService } from '../../../core/ui/aviso.service';
import { CompraDetalle as Compra } from '../../../core/modelos/compra.modelos';

/**
 * El documento de una compra, en solo lectura.
 *
 * <p>No es un formulario y no hay forma de editarlo: una compra registrada
 * movió stock y ocupa un correlativo. Lo único que se puede hacer es
 * anularla, que escribe los movimientos de vuelta y la deja marcada.
 */
@Component({
  selector: 'app-detalle-compra',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './detalle.html',
  styleUrl: './detalle.scss',
})
export class DetalleCompra {

  private readonly api = inject(CompraService);
  private readonly menu = inject(MenuService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly compra = signal<Compra | null>(null);
  protected readonly cargando = signal(true);
  protected readonly anulando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'compras')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  protected readonly sePuedeAnular = computed(() =>
    this.permisos().anular && this.compra()?.estado === 'registrada');

  constructor() {
    const id = Number(this.ruta.snapshot.paramMap.get('id'));
    this.cargar(id);
  }

  private cargar(id: number): void {
    this.cargando.set(true);
    this.api.obtener(id).subscribe({
      next: (c) => {
        this.compra.set(c);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró la compra.');
        this.cargando.set(false);
      },
    });
  }

  /**
   * Anula la compra.
   *
   * <p>Se advierte de lo que va a pasar con el stock antes de preguntar,
   * porque es la consecuencia que no se ve: lo que uno cree que está
   * haciendo es «marcar un documento», y lo que ocurre de verdad es que
   * sale mercadería del almacén.
   */
  anular(): void {
    const compra = this.compra();
    if (compra == null || !this.sePuedeAnular()) {
      return;
    }

    if (!confirm(`¿Anular la compra ${compra.referencia}?\n\n`
               + 'La mercadería saldrá del almacén y quedará registrada su '
               + 'salida en el kardex. El documento no se borra: queda '
               + 'marcado como anulado.')) {
      return;
    }

    this.anulando.set(true);
    this.error.set(null);

    this.api.anular(compra.id).subscribe({
      next: () => {
        this.avisos.exito(`Se anuló la compra ${compra.referencia}.`);
        this.anulando.set(false);
        this.cargar(compra.id);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.error?.detail ?? 'No se pudo anular la compra.');
        this.anulando.set(false);
      },
    });
  }
}
