import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';

import { AvisoService } from '../../../core/ui/aviso.service';
import { CategoriaService } from '../../../core/api/categoria.service';
import { COLORES } from '../../../core/modelos/categoria.modelos';

/** Alta y edición de una categoría. */
@Component({
  selector: 'app-formulario-categoria',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioCategoria {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(CategoriaService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly colores = COLORES;

  protected readonly id = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly esNueva = computed(() => this.id() === null);

  protected readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    descripcion: ['', Validators.maxLength(255)],
    color: ['#10b981', Validators.required],
    activo: [true],
  });

  /**
   * Los cambios del formulario, como señal. Un FormControl no lo es, así
   * que sin esto la vista previa se quedaría clavada en el valor inicial.
   */
  private readonly cambios = toSignal(this.formulario.valueChanges);

  /** Color elegido en este momento, para la muestra de abajo. */
  protected readonly colorActual = computed(() => {
    this.cambios();
    return this.formulario.getRawValue().color;
  });

  /** Nombre escrito, o un texto de relleno para que la muestra no quede vacía. */
  protected readonly nombreActual = computed(() => {
    this.cambios();
    return this.formulario.getRawValue().nombre.trim() || 'Nombre de la categoría';
  });

  constructor() {
    const parametro = this.ruta.snapshot.paramMap.get('id');
    if (parametro) {
      this.id.set(Number(parametro));
      this.cargar(Number(parametro));
    }
  }

  private cargar(id: number): void {
    this.cargando.set(true);
    this.api.obtener(id).subscribe({
      next: (c) => {
        this.formulario.patchValue({
          nombre: c.nombre,
          descripcion: c.descripcion ?? '',
          color: c.color,
          activo: c.activo,
        });
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró la categoría.');
        this.cargando.set(false);
      },
    });
  }

  elegirColor(valor: string): void {
    this.formulario.controls.color.setValue(valor);
  }

  /**
   * ¿El color elegido es uno de los doce de la paleta?
   *
   * Sirve para marcar el selector libre cuando el color viene de fuera, de
   * modo que siempre se vea cuál está seleccionado y no parezca que no hay
   * ninguno.
   */
  protected esColorDePaleta(): boolean {
    const actual = this.colorActual().toLowerCase();
    return this.colores.some((c) => c.valor === actual);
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
      nombre: v.nombre.trim(),
      descripcion: v.descripcion.trim() || null,
      color: v.color,
      activo: v.activo,
    };

    const id = this.id();
    const nuevo = id === null;
    const peticion = id === null ? this.api.crear(datos) : this.api.actualizar(id, datos);

    peticion.subscribe({
      next: (guardado) => {
        // Se avisa antes de navegar: el aviso vive en el armazón y
        // sobrevive al cambio de pantalla, que es cuando hace falta.
        this.avisos.exito(nuevo
          ? `Se creó «${guardado.nombre}».`
          : `Se guardaron los cambios de «${guardado.nombre}».`);
        this.router.navigate(['/categorias']);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(this.mensajeDe(e));
        this.guardando.set(false);
      },
    });
  }

  /** El backend responde con ProblemDetail; su `detail` ya está escrito
   *  para una persona, así que se muestra tal cual. */
  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo guardar la categoría.';
  }
}
