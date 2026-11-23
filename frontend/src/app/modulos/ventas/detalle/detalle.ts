import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { VentaService } from '../../../core/api/venta.service';
import { MenuService } from '../../../core/api/menu.service';
import { AuthService } from '../../../core/auth/auth.service';
import { AvisoService } from '../../../core/ui/aviso.service';
import { VentaDetalle as Venta } from '../../../core/modelos/venta.modelos';

/**
 * El comprobante de una venta, en solo lectura.
 *
 * <p>No es un formulario: una venta emitió un comprobante, movió stock y
 * ocupó un correlativo. Lo único que se puede hacer es anularla, y eso lo
 * decide un administrador.
 */
@Component({
  selector: 'app-detalle-venta',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './detalle.html',
  styleUrl: './detalle.scss',
})
export class DetalleVenta {

  private readonly api = inject(VentaService);
  private readonly menu = inject(MenuService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly venta = signal<Venta | null>(null);
  protected readonly cargando = signal(true);
  protected readonly anulando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly simbolo = computed(() =>
    this.auth.empresa()?.simboloMoneda ?? 'S/');

  protected readonly empresa = computed(() => this.auth.empresa());

  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'ventas')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  protected readonly sePuedeAnular = computed(() =>
    this.permisos().anular && this.venta()?.estado === 'pagada');

  constructor() {
    this.cargar(Number(this.ruta.snapshot.paramMap.get('id')));
  }

  private cargar(id: number): void {
    this.cargando.set(true);
    this.api.obtener(id).subscribe({
      next: (v) => {
        this.venta.set(v);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró la venta.');
        this.cargando.set(false);
      },
    });
  }

  /** Imprime solo el comprobante: lo demás está oculto al imprimir. */
  imprimir(): void {
    window.print();
  }

  anular(): void {
    const venta = this.venta();
    if (venta == null || !this.sePuedeAnular()) {
      return;
    }

    if (!confirm(`¿Anular ${venta.referencia}?\n\n`
               + 'La mercadería volverá al almacén y quedará registrada su '
               + 'entrada en el kardex. El comprobante no se borra: conserva '
               + 'su número y queda marcado como anulado.')) {
      return;
    }

    this.anulando.set(true);
    this.error.set(null);

    this.api.anular(venta.id).subscribe({
      next: () => {
        this.avisos.exito(`Se anuló ${venta.referencia}.`);
        this.anulando.set(false);
        this.cargar(venta.id);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.error?.detail ?? 'No se pudo anular la venta.');
        this.anulando.set(false);
      },
    });
  }
}
