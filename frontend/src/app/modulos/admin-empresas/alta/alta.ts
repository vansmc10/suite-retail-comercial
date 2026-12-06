import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';

import { AvisoService } from '../../../core/ui/aviso.service';
import { EmpresaAdminService } from '../../../core/api/empresa-admin.service';
import { Plan, Rubro } from '../../../core/modelos/empresa-admin.modelos';
import { mensajeDeError } from '../mensajes';

/**
 * Alta de una empresa cliente con su administrador inicial.
 *
 * <p>Las dos cosas van en una sola operación: una empresa sin nadie que
 * pueda entrar no sirve de nada, y el backend lo hace en una sola
 * transacción para no dejar una a medias.
 */
@Component({
  selector: 'app-alta-empresa',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './alta.html',
  styleUrl: './alta.scss',
})
export class AltaEmpresaPagina {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(EmpresaAdminService);
  private readonly avisos = inject(AvisoService);
  private readonly router = inject(Router);

  protected readonly rubros = signal<Rubro[]>([]);
  protected readonly planes = signal<Plan[]>([]);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly formulario = this.fb.nonNullable.group({
    razonSocial: ['', [Validators.required, Validators.maxLength(255)]],
    nombreComercial: ['', Validators.maxLength(255)],
    ruc: ['', Validators.pattern(/^(\d{11})?$/)],
    rubroId: [0, Validators.min(1)],
    planId: [0, Validators.min(1)],
    direccion: ['', Validators.maxLength(255)],
    ciudad: ['', Validators.maxLength(80)],
    telefono: ['', Validators.maxLength(30)],
    email: ['', [Validators.email, Validators.maxLength(255)]],
    fechaVencimiento: [''],
    adminNombre: ['', [Validators.required, Validators.maxLength(150)]],
    adminEmail: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    adminClave: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  private readonly cambios = toSignal(this.formulario.valueChanges);

  /** El plan elegido, para decir cuántos usuarios admite. */
  protected readonly planElegido = computed(() => {
    this.cambios();
    const id = Number(this.formulario.getRawValue().planId);
    return this.planes().find((p) => p.id === id) ?? null;
  });

  constructor() {
    this.api.catalogos().subscribe({
      next: (c) => {
        this.rubros.set(c.rubros);
        this.planes.set(c.planes);
      },
      error: () => this.error.set('No se pudieron cargar los rubros y planes. Reintenta en un momento.'),
    });
  }

  protected invalido(campo: string): boolean {
    const control = this.formulario.get(campo);
    return !!control && control.touched && control.invalid;
  }

  guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    this.error.set(null);

    const v = this.formulario.getRawValue();
    this.api.crear({
      empresa: {
        razonSocial: v.razonSocial.trim(),
        nombreComercial: v.nombreComercial.trim() || null,
        ruc: v.ruc.trim() || null,
        rubroId: Number(v.rubroId),
        planId: Number(v.planId),
        direccion: v.direccion.trim() || null,
        ciudad: v.ciudad.trim() || null,
        telefono: v.telefono.trim() || null,
        email: v.email.trim() || null,
        fechaVencimiento: v.fechaVencimiento || null,
      },
      administrador: {
        nombre: v.adminNombre.trim(),
        email: v.adminEmail.trim(),
        clave: v.adminClave,
      },
    }).subscribe({
      next: (empresa) => {
        this.avisos.exito(`Se creó «${empresa.nombreComercial ?? empresa.razonSocial}». `
                        + 'Entrega al cliente el correo y la contraseña del administrador.');
        this.router.navigate(['/admin/empresas', empresa.id]);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeError(e, 'No se pudo crear la empresa.'));
        this.guardando.set(false);
      },
    });
  }
}
