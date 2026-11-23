import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';

import { AvisoService } from '../../../core/ui/aviso.service';
import { ProveedorService } from '../../../core/api/proveedor.service';
import { TIPOS_DOCUMENTO } from '../../../core/modelos/proveedor.modelos';

/** Alta y edición de un proveedor. */
@Component({
  selector: 'app-formulario-proveedor',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioProveedor {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(ProveedorService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly tipos = TIPOS_DOCUMENTO;

  protected readonly id = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly esNuevo = computed(() => this.id() === null);

  protected readonly formulario = this.fb.nonNullable.group({
    tipoDocumento: ['RUC', Validators.required],
    numeroDocumento: ['', Validators.maxLength(20)],
    razonSocial: ['', [Validators.required, Validators.maxLength(255)]],
    contacto: ['', Validators.maxLength(255)],
    telefono: ['', Validators.maxLength(30)],
    email: ['', [Validators.email, Validators.maxLength(255)]],
    direccion: ['', Validators.maxLength(255)],
    activo: [true],
  });

  /**
   * Los cambios del formulario, como señal.
   *
   * Un FormControl no es una señal, así que sin esto la ayuda del documento
   * se quedaría clavada en el valor inicial. Es la misma razón por la que el
   * margen del formulario de productos lo necesita.
   */
  private readonly cambios = toSignal(this.formulario.valueChanges);

  /** El tipo elegido ahora mismo, con los dígitos que exige. */
  protected readonly tipoActual = computed(() => {
    this.cambios();
    const valor = this.formulario.getRawValue().tipoDocumento;
    return this.tipos.find((t) => t.valor === valor) ?? this.tipos[0];
  });

  /**
   * ¿El documento escrito tiene la longitud que pide su tipo?
   *
   * Se avisa mientras se escribe en vez de esperar al guardado: el servidor
   * lo rechaza igual, pero enterarse después de rellenar toda la ficha es
   * una pérdida de tiempo evitable.
   */
  protected readonly documentoIncompleto = computed(() => {
    this.cambios();
    const { digitos } = this.tipoActual();
    const numero = this.formulario.getRawValue().numeroDocumento.trim();

    if (digitos === null || numero === '') {
      return false;
    }
    return !new RegExp(`^\\d{${digitos}}$`).test(numero);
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
      next: (p) => {
        this.formulario.patchValue({
          tipoDocumento: p.tipoDocumento,
          numeroDocumento: p.numeroDocumento ?? '',
          razonSocial: p.razonSocial,
          contacto: p.contacto ?? '',
          telefono: p.telefono ?? '',
          email: p.email ?? '',
          direccion: p.direccion ?? '',
          activo: p.activo,
        });
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró el proveedor.');
        this.cargando.set(false);
      },
    });
  }

  guardar(): void {
    if (this.formulario.invalid || this.documentoIncompleto()) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    this.error.set(null);

    const v = this.formulario.getRawValue();
    const datos = {
      tipoDocumento: v.tipoDocumento,
      numeroDocumento: v.numeroDocumento.trim() || null,
      razonSocial: v.razonSocial.trim(),
      contacto: v.contacto.trim() || null,
      telefono: v.telefono.trim() || null,
      email: v.email.trim() || null,
      direccion: v.direccion.trim() || null,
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
          ? `Se creó «${guardado.razonSocial}».`
          : `Se guardaron los cambios de «${guardado.razonSocial}».`);
        this.router.navigate(['/proveedores']);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(this.mensajeDe(e));
        this.guardando.set(false);
      },
    });
  }

  /** El `detail` del backend ya está escrito para una persona. */
  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo guardar el proveedor.';
  }
}
