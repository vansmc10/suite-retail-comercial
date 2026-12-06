import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AvisoService } from '../../../core/ui/aviso.service';
import { EmpresaAdminService } from '../../../core/api/empresa-admin.service';
import { EmpresaResumenAdmin } from '../../../core/modelos/empresa-admin.modelos';
import { mensajeDeCarga } from '../../../core/ui/mensajes';

/**
 * Listado de empresas cliente de la plataforma.
 *
 * <p>Sin paginación: una plataforma de este tamaño tiene decenas de clientes,
 * y el superadministrador quiere verlos todos de un vistazo.
 */
@Component({
  selector: 'app-lista-empresas',
  imports: [FormsModule, RouterLink],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaEmpresas {

  private readonly api = inject(EmpresaAdminService);
  private readonly avisos = inject(AvisoService);
  private readonly router = inject(Router);

  protected readonly empresas = signal<EmpresaResumenAdmin[]>([]);
  protected readonly cargando = signal(false);
  protected readonly cargado = signal(false);
  protected readonly error = signal<string | null>(null);

  protected texto = '';
  protected readonly soloActivas = signal(false);

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor() {
    this.cargar();
  }

  alEscribir(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.cargar(), 300);
  }

  alternarActivas(): void {
    this.soloActivas.update((v) => !v);
    this.cargar();
  }

  limpiar(): void {
    this.texto = '';
    this.soloActivas.set(false);
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar(this.texto, this.soloActivas()).subscribe({
      next: (lista) => {
        this.empresas.set(lista);
        this.cargado.set(true);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el listado de empresas'));
        this.cargado.set(false);
        this.cargando.set(false);
      },
    });
  }

  abrir(empresa: EmpresaResumenAdmin): void {
    this.router.navigate(['/admin/empresas', empresa.id]);
  }

  /**
   * Activa o desactiva una empresa desde el listado.
   *
   * <p>Desactivar se confirma porque deja a todos sus usuarios fuera en el
   * acto; reactivar no hace daño a nadie y va directo.
   */
  alternarEstado(empresa: EmpresaResumenAdmin, evento: Event): void {
    evento.stopPropagation();
    const activar = !empresa.activo;

    if (!activar && !confirm(`¿Desactivar «${this.nombre(empresa)}»?\n\n`
        + 'Sus usuarios dejarán de poder entrar. No se borra ningún dato: '
        + 'al reactivarla, todo sigue donde quedó.')) {
      return;
    }

    this.api.cambiarEstado(empresa.id, activar).subscribe({
      next: () => {
        this.avisos.exito(activar
          ? `«${this.nombre(empresa)}» vuelve a tener acceso.`
          : `«${this.nombre(empresa)}» quedó desactivada.`);
        this.cargar();
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(e.error?.detail ?? 'No se pudo cambiar el estado de la empresa.'),
    });
  }

  protected nombre(empresa: EmpresaResumenAdmin): string {
    return empresa.nombreComercial ?? empresa.razonSocial;
  }

  /** 2026-12-31 → 31/12/2026. */
  protected fecha(iso: string | null): string {
    if (!iso) return '';
    const [a, m, d] = iso.split('-');
    return `${d}/${m}/${a}`;
  }
}
