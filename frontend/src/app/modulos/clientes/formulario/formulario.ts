import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';

import { ClienteService } from '../../../core/api/cliente.service';
import { AvisoService } from '../../../core/ui/aviso.service';
import { TIPOS_DOCUMENTO_CLIENTE } from '../../../core/modelos/cliente.modelos';

/** Alta y edición de un cliente. */
@Component({
  selector: 'app-formulario-cliente',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioCliente {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(ClienteService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly tipos = TIPOS_DOCUMENTO_CLIENTE;

  protected readonly id = signal<number | null>(null);
  protected readonly guardando = signal(false);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly esNuevo = computed(() => this.id() === null);

  protected readonly formulario = this.fb.nonNullable.group({
    tipoDocumento: ['DNI', Validators.required],
    numeroDocumento: ['', Validators.maxLength(20)],
    nombre: ['', [Validators.required, Validators.maxLength(255)]],
    telefono: ['', Validators.maxLength(30)],
    email: ['', [Validators.email, Validators.maxLength(255)]],
    direccion: ['', Validators.maxLength(255)],
    creditoLimite: [0, [Validators.required, Validators.min(0)]],
    activo: [true],
  });

  /** Un FormControl no es una señal; sin esto las ayudas no se recalculan. */
  private readonly cambios = toSignal(this.formulario.valueChanges);

  protected readonly tipoActual = computed(() => {
    this.cambios();
    const valor = this.formulario.getRawValue().tipoDocumento;
    return this.tipos.find((t) => t.valor === valor) ?? this.tipos[0];
  });

  /** ¿El documento escrito tiene la longitud que pide su tipo? */
  protected readonly documentoIncompleto = computed(() => {
    this.cambios();
    const { digitos } = this.tipoActual();
    const numero = this.formulario.getRawValue().numeroDocumento.trim();

    if (digitos === null || numero === '') {
      return false;
    }
    return !new RegExp(`^\\d{${digitos}}$`).test(numero);
  });

  /** Se le fía: el formulario lo dice con palabras, no con un número suelto. */
  protected readonly tieneCredito = computed(() => {
    this.cambios();
    return Number(this.formulario.getRawValue().creditoLimite) > 0;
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
          tipoDocumento: c.tipoDocumento,
          numeroDocumento: c.numeroDocumento ?? '',
          nombre: c.nombre,
          telefono: c.telefono ?? '',
          email: c.email ?? '',
          direccion: c.direccion ?? '',
          creditoLimite: c.creditoLimite,
          activo: c.activo,
        });
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se encontró el cliente.');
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
      nombre: v.nombre.trim(),
      telefono: v.telefono.trim() || null,
      email: v.email.trim() || null,
      direccion: v.direccion.trim() || null,
      creditoLimite: Number(v.creditoLimite) || 0,
      activo: v.activo,
    };

    const id = this.id();
    const nuevo = id === null;
    const peticion = nuevo ? this.api.crear(datos) : this.api.actualizar(id!, datos);

    peticion.subscribe({
      next: (guardado) => {
        this.avisos.exito(nuevo
          ? `Se creó «${guardado.nombre}».`
          : `Se guardaron los cambios de «${guardado.nombre}».`);
        this.router.navigate(['/clientes']);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(this.mensajeDe(e));
        this.guardando.set(false);
      },
    });
  }

  private mensajeDe(e: HttpErrorResponse): string {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    if (e.error?.errores) {
      return Object.values(e.error.errores as Record<string, string>).join(' ');
    }
    return e.error?.detail ?? 'No se pudo guardar el cliente.';
  }
}
