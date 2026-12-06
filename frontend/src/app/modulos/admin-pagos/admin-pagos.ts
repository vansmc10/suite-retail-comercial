import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AvisoService } from '../../core/ui/aviso.service';
import { EmpresaAdminService } from '../../core/api/empresa-admin.service';
import { PlataformaService } from '../../core/api/plataforma.service';
import { EmpresaResumenAdmin } from '../../core/modelos/empresa-admin.modelos';
import {
  METODOS,
  MetodoPago,
  Pago,
  ResumenPagos,
  fechaCorta,
  hoyIso,
  nombreDeMetodo,
} from '../../core/modelos/plataforma.modelos';
import { mensajeDeCarga } from '../../core/ui/mensajes';
import { mensajeDeError } from '../admin-empresas/mensajes';

/**
 * Cobros de la plataforma: registrar uno a mano y ver el historial.
 *
 * <p>Los cobros de una suscripción se registran solos al emitirla; aquí se
 * anota lo que entra por fuera, como el mes de un cliente que aún no renueva.
 */
@Component({
  selector: 'app-admin-pagos',
  imports: [DecimalPipe, FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './admin-pagos.html',
  styleUrl: './admin-pagos.scss',
})
export class AdminPagos {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(PlataformaService);
  private readonly empresasApi = inject(EmpresaAdminService);
  private readonly avisos = inject(AvisoService);

  protected readonly metodos = METODOS;
  protected readonly metodo = nombreDeMetodo;
  protected readonly fecha = fechaCorta;

  protected readonly pagos = signal<Pago[]>([]);
  protected readonly resumen = signal<ResumenPagos | null>(null);
  protected readonly empresas = signal<EmpresaResumenAdmin[]>([]);
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorFormulario = signal<string | null>(null);

  /** Filtro del historial por periodo, AAAA-MM. */
  protected periodo = '';

  protected readonly formulario = this.fb.nonNullable.group({
    empresaId: [0, Validators.min(1)],
    monto: [0, [Validators.required, Validators.min(0.01)]],
    periodo: [hoyIso().slice(0, 7), [Validators.required, Validators.pattern(/^\d{4}-(0[1-9]|1[0-2])$/)]],
    metodoPago: ['transferencia' as MetodoPago, Validators.required],
    fecha: [hoyIso(), Validators.required],
    nota: ['', Validators.maxLength(255)],
  });

  constructor() {
    this.empresasApi.listar().subscribe({
      next: (lista) => this.empresas.set(lista),
      error: () => undefined,
    });
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.resumenPagos().subscribe({
      next: (r) => this.resumen.set(r),
      error: () => this.resumen.set(null),
    });
    this.api.pagos(this.periodo).subscribe({
      next: (lista) => {
        this.pagos.set(lista);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el historial de pagos'));
        this.cargando.set(false);
      },
    });
  }

  /** Al elegir la empresa, se propone el precio mensual de su plan. */
  alElegirEmpresa(): void {
    const id = Number(this.formulario.controls.empresaId.value);
    const empresa = this.empresas().find((e) => e.id === id);
    if (empresa?.planPrecioMensual != null) {
      this.formulario.controls.monto.setValue(empresa.planPrecioMensual);
    }
  }

  protected invalido(campo: string): boolean {
    const control = this.formulario.get(campo);
    return !!control && control.touched && control.invalid;
  }

  registrar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    this.errorFormulario.set(null);

    const v = this.formulario.getRawValue();
    this.api.registrarPago({
      empresaId: Number(v.empresaId),
      monto: Number(v.monto),
      periodo: v.periodo,
      metodoPago: v.metodoPago,
      fecha: v.fecha,
      nota: v.nota.trim() || null,
    }).subscribe({
      next: (p) => {
        this.guardando.set(false);
        this.avisos.exito(`Se registró el pago de ${p.empresa} por S/ ${p.monto}.`);
        this.formulario.reset();
        this.cargar();
      },
      error: (e: HttpErrorResponse) => {
        this.errorFormulario.set(mensajeDeError(e, 'No se pudo registrar el pago.'));
        this.guardando.set(false);
      },
    });
  }

  /**
   * Anula un pago registrado por error. No se borra: queda tachado, con su
   * motivo, y deja de sumar.
   */
  anular(pago: Pago): void {
    const motivo = prompt(`¿Por qué se anula el pago de ${pago.empresa} por S/ ${pago.monto}?\n\n`
                          + 'Dejará de sumar en lo cobrado, pero queda en el historial.');
    if (motivo === null) return;
    if (!motivo.trim()) {
      this.error.set('Para anular un pago hay que escribir el motivo.');
      return;
    }
    this.api.anularPago(pago.id, motivo.trim()).subscribe({
      next: () => {
        this.avisos.exito('Pago anulado.');
        this.cargar();
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(mensajeDeError(e, 'No se pudo anular el pago.')),
    });
  }
}
