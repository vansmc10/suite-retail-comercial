import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';

import { AvisoService } from '../../../core/ui/aviso.service';
import { ProductoService } from '../../../core/api/producto.service';
import { AuthService } from '../../../core/auth/auth.service';
import { AFECTACIONES_IGV, Opcion } from '../../../core/modelos/producto.modelos';

/** Alta y edición de un producto. */
@Component({
  selector: 'app-formulario-producto',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioProducto {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(ProductoService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  protected readonly afectaciones = AFECTACIONES_IGV;
  protected readonly categorias = signal<Opcion[]>([]);
  protected readonly unidades = signal<Opcion[]>([]);

  protected readonly id = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly esNuevo = computed(() => this.id() === null);
  protected readonly moneda = computed(() => this.auth.empresa()?.simboloMoneda ?? '');

  protected readonly formulario = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.maxLength(60)]],
    codigoBarras: ['', Validators.maxLength(60)],
    nombre: ['', [Validators.required, Validators.maxLength(255)]],
    descripcion: ['', Validators.maxLength(255)],
    categoriaId: [null as number | null],
    unidadId: [null as number | null],
    precioCompra: [0, [Validators.required, Validators.min(0)]],
    precioVenta: [0, [Validators.required, Validators.min(0)]],
    stockMinimo: [0, [Validators.required, Validators.min(0)]],
    tipoAfectacionIgv: ['10', Validators.required],
    activo: [true],
  });

  /** Margen sobre el precio de compra, en vivo. */
  /** Los cambios del formulario, como señal. */
  private readonly cambios = toSignal(this.formulario.valueChanges);

  protected readonly margen = computed(() => {
    this.cambios();
    const v = this.formulario.getRawValue();
    const compra = Number(v.precioCompra) || 0;
    const venta = Number(v.precioVenta) || 0;
    if (compra <= 0) return null;
    return ((venta - compra) / compra) * 100;
  });

  constructor() {
    this.api.categorias().subscribe({ next: (l) => this.categorias.set(l) });
    this.api.unidades().subscribe({ next: (l) => this.unidades.set(l) });

    const parametro = this.ruta.snapshot.paramMap.get('id');
    if (parametro) {
      this.id.set(Number(parametro));
      this.cargar(Number(parametro));
    }
  }

  private cargar(id: number): void {
    this.cargando.set(true);
    this.api.obtener(id).subscribe({
      next: (p) => {
        this.formulario.patchValue({
          codigo: p.codigo,
          codigoBarras: p.codigoBarras ?? '',
          nombre: p.nombre,
          descripcion: p.descripcion ?? '',
          categoriaId: p.categoriaId,
          unidadId: p.unidadId,
          precioCompra: p.precioCompra,
          precioVenta: p.precioVenta,
          stockMinimo: p.stockMinimo,
          tipoAfectacionIgv: p.tipoAfectacionIgv,
          activo: p.activo,
        });
        this.formulario.controls.codigo.disable();
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró el producto.');
        this.cargando.set(false);
      },
    });
  }

  guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    this.error.set(null);

    const v = this.formulario.getRawValue();
    const datos = {
      codigo: v.codigo.trim(),
      codigoBarras: v.codigoBarras.trim() || null,
      nombre: v.nombre.trim(),
      descripcion: v.descripcion.trim() || null,
      categoriaId: v.categoriaId,
      unidadId: v.unidadId,
      proveedorId: null,
      precioCompra: Number(v.precioCompra),
      precioVenta: Number(v.precioVenta),
      stockMinimo: Number(v.stockMinimo),
      tipoAfectacionIgv: v.tipoAfectacionIgv,
      activo: v.activo,
    };

    const id = this.id();
    const nuevo = id === null;
    const peticion = id === null
      ? this.api.crear(datos)
      : this.api.actualizar(id, datos);

    peticion.subscribe({
      next: (guardado) => {
        this.avisos.exito(nuevo
          ? `Se creó «${guardado.nombre}».`
          : `Se guardaron los cambios de «${guardado.nombre}».`);
        this.router.navigate(['/productos']);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(this.mensajeDe(e));
        this.guardando.set(false);
      },
    });
  }

  /** Traduce la respuesta de error a algo que se pueda leer. */
  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) {
      return 'No hay conexión con el servidor.';
    }
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo guardar el producto.';
  }
}
