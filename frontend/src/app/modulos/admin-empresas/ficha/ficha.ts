import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { DecimalPipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';

import { AvisoService } from '../../../core/ui/aviso.service';
import { EmpresaAdminService } from '../../../core/api/empresa-admin.service';
import { PlataformaService } from '../../../core/api/plataforma.service';
import {
  METODOS,
  MetodoPago,
  PlanResumen,
  Suscripcion,
  TipoDescuento,
  Unidad,
  calcularSuscripcion,
  fechaCorta,
  hoyIso,
  nombreDeCiclo,
  nombreDeMetodo,
} from '../../../core/modelos/plataforma.modelos';
import {
  EmpresaDetalleAdmin,
  ModuloEmpresa,
  ROLES_ASIGNABLES,
  Rubro,
  UsuarioEmpresa,
} from '../../../core/modelos/empresa-admin.modelos';
import { mensajeDeError } from '../mensajes';

type Pestana = 'datos' | 'suscripcion' | 'modulos' | 'usuarios';

/**
 * Ficha de una empresa cliente: sus datos, los módulos que ve y sus usuarios.
 *
 * <p>Las tres cosas en una sola pantalla con pestañas porque es lo que el
 * superadministrador revisa junto cuando un cliente llama: «¿por qué no veo
 * tal módulo?» o «olvidé mi contraseña».
 */
@Component({
  selector: 'app-ficha-empresa',
  imports: [ReactiveFormsModule, FormsModule, RouterLink, DecimalPipe],
  templateUrl: './ficha.html',
  styleUrl: './ficha.scss',
})
export class FichaEmpresa {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(EmpresaAdminService);
  private readonly avisos = inject(AvisoService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly plataforma = inject(PlataformaService);

  protected readonly roles = ROLES_ASIGNABLES;

  protected readonly id = Number(this.ruta.snapshot.paramMap.get('id'));
  protected readonly pestana = signal<Pestana>('datos');

  protected readonly empresa = signal<EmpresaDetalleAdmin | null>(null);
  protected readonly rubros = signal<Rubro[]>([]);
  /** Todos los planes, activos o no, con su precio mensual. */
  protected readonly todosLosPlanes = signal<PlanResumen[]>([]);

  /**
   * Los planes que se pueden elegir para esta empresa: los activos y, si el
   * suyo está desactivado, también el suyo, que puede conservar y renovar.
   */
  protected readonly planes = computed(() => {
    const actual = this.empresa()?.planId;
    return this.todosLosPlanes().filter((p) => p.activo || p.id === actual);
  });

  protected readonly ciclo = nombreDeCiclo;
  protected readonly metodo = nombreDeMetodo;
  protected readonly metodos = METODOS;
  protected readonly fecha = fechaCorta;
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly nombre = computed(() => {
    const e = this.empresa();
    return e ? (e.nombreComercial ?? e.razonSocial) : '';
  });

  // ---------------------------------------------------------------- Datos

  protected readonly guardandoDatos = signal(false);
  protected readonly errorDatos = signal<string | null>(null);

  protected readonly datos = this.fb.nonNullable.group({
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
  });

  // -------------------------------------------------------------- Módulos

  protected readonly modulos = signal<ModuloEmpresa[]>([]);
  /** Lo marcado en pantalla, que puede diferir de lo guardado. */
  protected readonly marcados = signal<ReadonlySet<string>>(new Set());
  protected readonly guardandoModulos = signal(false);
  protected readonly errorModulos = signal<string | null>(null);

  /** ¿Hay una selección manual guardada, o manda el rubro? */
  protected readonly seleccionManual = computed(() => this.modulos().some((m) => m.manual));

  /** ¿Lo marcado difiere de lo que la empresa ve ahora? */
  protected readonly modulosCambiados = computed(() => {
    const marcados = this.marcados();
    return this.modulos().some((m) => m.enPlan && marcados.has(m.slug) !== m.visible);
  });

  // ------------------------------------------------------------- Usuarios

  protected readonly usuarios = signal<UsuarioEmpresa[]>([]);
  protected readonly creandoUsuario = signal(false);
  protected readonly errorUsuarios = signal<string | null>(null);
  protected readonly formularioUsuarioAbierto = signal(false);

  /** Usuario al que se le está reponiendo la contraseña. */
  protected readonly claveDe = signal<number | null>(null);
  protected claveNueva = '';

  protected readonly nuevoUsuario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(150)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    rol: ['cajero' as 'administrador' | 'cajero' | 'almacenero', Validators.required],
    cargo: ['', Validators.maxLength(100)],
    clave: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  protected readonly usuariosActivos = computed(() => this.usuarios().filter((u) => u.activo).length);

  constructor() {
    this.api.catalogos().subscribe({
      next: (c) => this.rubros.set(c.rubros),
      error: () => undefined,
    });
    this.plataforma.planes().subscribe({
      next: (lista) => this.todosLosPlanes.set(lista),
      error: () => undefined,
    });
    this.cargar();
    this.cargarSuscripciones();
    this.cargarModulos();
    this.cargarUsuarios();
  }

  // ---------------------------------------------------------------- Datos

  private cargar(): void {
    this.api.obtener(this.id).subscribe({
      next: (e) => {
        this.mostrar(e);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.status === 404 ? 'No se encontró la empresa.'
                                        : mensajeDeError(e, 'No se pudo cargar la empresa.'));
        this.cargando.set(false);
      },
    });
  }

  private mostrar(e: EmpresaDetalleAdmin): void {
    this.empresa.set(e);
    // La suscripción propone, por defecto, renovar el plan que ya tiene.
    if (this.suscripcion.pristine && e.planId) {
      this.suscripcion.controls.planId.setValue(e.planId);
    }
    this.datos.reset({
      razonSocial: e.razonSocial,
      nombreComercial: e.nombreComercial ?? '',
      ruc: e.ruc ?? '',
      rubroId: e.rubroId,
      planId: e.planId ?? 0,
      direccion: e.direccion ?? '',
      ciudad: e.ciudad ?? '',
      telefono: e.telefono ?? '',
      email: e.email ?? '',
      fechaVencimiento: e.fechaVencimiento ?? '',
    });
  }

  protected invalido(campo: string): boolean {
    const control = this.datos.get(campo);
    return !!control && control.touched && control.invalid;
  }

  guardarDatos(): void {
    if (this.datos.invalid) {
      this.datos.markAllAsTouched();
      return;
    }
    this.guardandoDatos.set(true);
    this.errorDatos.set(null);

    const v = this.datos.getRawValue();

    this.api.actualizar(this.id, {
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
    }).subscribe({
      next: (e) => {
        this.mostrar(e);
        this.guardandoDatos.set(false);
        this.avisos.exito(`Se guardaron los datos de «${this.nombre()}».`);
        // El plan y el rubro deciden qué módulos se pueden mostrar: si
        // cambiaron, la pestaña de módulos tiene que reflejarlo.
        this.cargarModulos();
      },
      error: (e: HttpErrorResponse) => {
        this.errorDatos.set(mensajeDeError(e, 'No se pudieron guardar los datos.'));
        this.guardandoDatos.set(false);
      },
    });
  }

  alternarEstado(): void {
    const e = this.empresa();
    if (!e) return;
    const activar = !e.activo;

    if (!activar && !confirm(`¿Desactivar «${this.nombre()}»?\n\n`
        + 'Sus usuarios dejarán de poder entrar. No se borra ningún dato.')) {
      return;
    }

    this.api.cambiarEstado(this.id, activar).subscribe({
      next: (actualizada) => {
        this.mostrar(actualizada);
        this.avisos.exito(activar ? 'La empresa vuelve a tener acceso.'
                                  : 'La empresa quedó desactivada.');
      },
      error: (err: HttpErrorResponse) =>
        this.error.set(mensajeDeError(err, 'No se pudo cambiar el estado de la empresa.')),
    });
  }

  // ---------------------------------------------------------- Suscripción

  protected readonly suscripciones = signal<Suscripcion[]>([]);
  protected readonly generando = signal(false);
  protected readonly errorSuscripcion = signal<string | null>(null);

  protected readonly suscripcion = this.fb.nonNullable.group({
    planId: [0, Validators.min(1)],
    duracion: [1, [Validators.required, Validators.min(1), Validators.max(366)]],
    unidad: ['meses' as Unidad, Validators.required],
    descuento: [0, [Validators.required, Validators.min(0)]],
    tipoDescuento: ['monto' as TipoDescuento, Validators.required],
    metodo: ['transferencia' as MetodoPago, Validators.required],
    nota: ['', Validators.maxLength(255)],
  });

  private readonly valoresSuscripcion = toSignal(this.suscripcion.valueChanges);

  /**
   * El resumen que se recalcula mientras se escribe, con la misma fórmula
   * que el backend. Lo que vale es lo que devuelve el servidor al emitir.
   */
  protected readonly cotizacion = computed(() => {
    this.valoresSuscripcion();
    const v = this.suscripcion.getRawValue();
    const plan = this.todosLosPlanes().find((p) => p.id === Number(v.planId));
    const duracion = Number(v.duracion);
    if (!plan || !(duracion >= 1)) return null;
    return {
      plan,
      ...calcularSuscripcion(plan.precioMensual, duracion, v.unidad, Number(v.descuento) || 0,
                             v.tipoDescuento, this.empresa()?.fechaVencimiento ?? null, hoyIso()),
    };
  });

  private cargarSuscripciones(): void {
    this.plataforma.suscripciones(this.id).subscribe({
      next: (lista) => this.suscripciones.set(lista),
      error: (e: HttpErrorResponse) =>
        this.errorSuscripcion.set(mensajeDeError(e, 'No se pudo cargar el historial.')),
    });
  }

  protected suscripcionInvalida(campo: string): boolean {
    const control = this.suscripcion.get(campo);
    return !!control && control.touched && control.invalid;
  }

  /**
   * Cobra la suscripción: guarda el comprobante, registra el pago, cambia el
   * plan y el vencimiento de la empresa, y abre el ticket para imprimirlo.
   */
  generarSuscripcion(): void {
    const c = this.cotizacion();
    if (this.suscripcion.invalid || !c) {
      this.suscripcion.markAllAsTouched();
      return;
    }
    if (c.descuentoInvalido) {
      this.errorSuscripcion.set('El descuento no puede pasar del subtotal ni del 100 %.');
      return;
    }
    if (!confirm(`¿Cobrar S/ ${c.total.toFixed(2)} por el plan ${c.plan.nombre}?\n\n`
        + `Vigencia: del ${fechaCorta(c.inicio)} al ${fechaCorta(c.fin)}.`)) {
      return;
    }

    this.generando.set(true);
    this.errorSuscripcion.set(null);

    const v = this.suscripcion.getRawValue();
    this.plataforma.generarSuscripcion(this.id, {
      planId: Number(v.planId),
      duracion: Number(v.duracion),
      unidad: v.unidad,
      descuento: Number(v.descuento) || 0,
      tipoDescuento: v.tipoDescuento,
      metodo: v.metodo,
      nota: v.nota.trim() || null,
    }).subscribe({
      next: (ticket) => {
        this.avisos.exito(`Suscripción ${ticket.suscripcion.numero} cobrada.`);
        this.router.navigate(['/admin/suscripciones', ticket.suscripcion.id, 'ticket']);
      },
      error: (e: HttpErrorResponse) => {
        this.errorSuscripcion.set(mensajeDeError(e, 'No se pudo generar la suscripción.'));
        this.generando.set(false);
      },
    });
  }

  protected unidad(unidad: string, cantidad: number): string {
    const nombres: Record<string, [string, string]> = {
      dias: ['día', 'días'], meses: ['mes', 'meses'], anios: ['año', 'años'],
    };
    const [uno, varios] = nombres[unidad] ?? [unidad, unidad];
    return cantidad === 1 ? uno : varios;
  }

  // -------------------------------------------------------------- Módulos

  private cargarModulos(): void {
    this.api.modulos(this.id).subscribe({
      next: (lista) => this.mostrarModulos(lista),
      error: (e: HttpErrorResponse) =>
        this.errorModulos.set(mensajeDeError(e, 'No se pudieron cargar los módulos.')),
    });
  }

  private mostrarModulos(lista: ModuloEmpresa[]): void {
    this.modulos.set(lista);
    this.marcados.set(new Set(lista.filter((m) => m.visible).map((m) => m.slug)));
  }

  alternarModulo(modulo: ModuloEmpresa): void {
    if (!modulo.enPlan) return;
    this.marcados.update((actual) => {
      const nuevo = new Set(actual);
      if (nuevo.has(modulo.slug)) {
        nuevo.delete(modulo.slug);
      } else {
        nuevo.add(modulo.slug);
      }
      return nuevo;
    });
  }

  guardarModulos(): void {
    this.guardandoModulos.set(true);
    this.errorModulos.set(null);

    this.api.grabarModulos(this.id, [...this.marcados()]).subscribe({
      next: (lista) => {
        this.mostrarModulos(lista);
        this.guardandoModulos.set(false);
        this.avisos.exito('Módulos guardados. La empresa los verá la próxima vez que cargue el menú.');
      },
      error: (e: HttpErrorResponse) => {
        this.errorModulos.set(mensajeDeError(e, 'No se pudieron guardar los módulos.'));
        this.guardandoModulos.set(false);
      },
    });
  }

  segunRubro(): void {
    this.guardandoModulos.set(true);
    this.errorModulos.set(null);

    this.api.segunRubro(this.id).subscribe({
      next: (lista) => {
        this.mostrarModulos(lista);
        this.guardandoModulos.set(false);
        this.avisos.exito('La empresa vuelve a ver los módulos que trae su rubro.');
      },
      error: (e: HttpErrorResponse) => {
        this.errorModulos.set(mensajeDeError(e, 'No se pudo volver a la selección del rubro.'));
        this.guardandoModulos.set(false);
      },
    });
  }

  // ------------------------------------------------------------- Usuarios

  private cargarUsuarios(): void {
    this.api.usuarios(this.id).subscribe({
      next: (lista) => this.usuarios.set(lista),
      error: (e: HttpErrorResponse) =>
        this.errorUsuarios.set(mensajeDeError(e, 'No se pudieron cargar los usuarios.')),
    });
  }

  protected usuarioInvalido(campo: string): boolean {
    const control = this.nuevoUsuario.get(campo);
    return !!control && control.touched && control.invalid;
  }

  crearUsuario(): void {
    if (this.nuevoUsuario.invalid) {
      this.nuevoUsuario.markAllAsTouched();
      return;
    }
    this.creandoUsuario.set(true);
    this.errorUsuarios.set(null);

    const v = this.nuevoUsuario.getRawValue();
    this.api.crearUsuario(this.id, {
      nombre: v.nombre.trim(),
      email: v.email.trim(),
      rol: v.rol,
      cargo: v.cargo.trim() || null,
      clave: v.clave,
    }).subscribe({
      next: (u) => {
        this.creandoUsuario.set(false);
        this.formularioUsuarioAbierto.set(false);
        this.nuevoUsuario.reset();
        this.avisos.exito(`Se creó el usuario ${u.email}. Entrégale su contraseña inicial.`);
        this.cargarUsuarios();
      },
      error: (e: HttpErrorResponse) => {
        this.errorUsuarios.set(mensajeDeError(e, 'No se pudo crear el usuario.'));
        this.creandoUsuario.set(false);
      },
    });
  }

  abrirClave(usuario: UsuarioEmpresa): void {
    this.claveNueva = '';
    this.claveDe.set(this.claveDe() === usuario.id ? null : usuario.id);
  }

  guardarClave(usuario: UsuarioEmpresa): void {
    if (this.claveNueva.length < 8 || this.claveNueva.length > 72) {
      this.errorUsuarios.set('La contraseña debe tener entre 8 y 72 caracteres.');
      return;
    }
    this.errorUsuarios.set(null);

    this.api.cambiarClave(this.id, usuario.id, this.claveNueva).subscribe({
      next: () => {
        this.claveDe.set(null);
        this.claveNueva = '';
        this.avisos.exito(`Se repuso la contraseña de ${usuario.email}.`);
      },
      error: (e: HttpErrorResponse) =>
        this.errorUsuarios.set(mensajeDeError(e, 'No se pudo reponer la contraseña.')),
    });
  }

  alternarUsuario(usuario: UsuarioEmpresa): void {
    const activar = !usuario.activo;
    if (!activar && !confirm(`¿Desactivar a ${usuario.nombre}?\n\nNo podrá entrar hasta que se le reactive.`)) {
      return;
    }
    this.errorUsuarios.set(null);

    this.api.cambiarEstadoUsuario(this.id, usuario.id, activar).subscribe({
      next: () => {
        this.avisos.exito(activar ? `${usuario.nombre} puede volver a entrar.`
                                  : `${usuario.nombre} quedó desactivado.`);
        this.cargarUsuarios();
      },
      error: (e: HttpErrorResponse) =>
        this.errorUsuarios.set(mensajeDeError(e, 'No se pudo cambiar el estado del usuario.')),
    });
  }

  /** 2026-12-05T09:30 → 05/12/2026 09:30. */
  protected fechaHora(iso: string | null): string {
    if (!iso) return '';
    const [fecha, hora] = iso.split('T');
    const [a, m, d] = fecha.split('-');
    return `${d}/${m}/${a}${hora ? ' ' + hora : ''}`;
  }
}
