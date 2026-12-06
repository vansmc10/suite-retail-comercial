import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { forkJoin, of } from 'rxjs';

import { AvisoService } from '../../../core/ui/aviso.service';
import { PlataformaService } from '../../../core/api/plataforma.service';
import { CICLOS, Ciclo, ModuloCatalogo } from '../../../core/modelos/plataforma.modelos';
import { mensajeDeError } from '../../admin-empresas/mensajes';

interface Grupo {
  nombre: string;
  modulos: ModuloCatalogo[];
}

/**
 * Alta y edición de un plan: precio, ciclo, límite de usuarios y los módulos
 * que incluye.
 *
 * <p>El slug solo se escribe al crear: es el identificador interno y no
 * cambia después.
 */
@Component({
  selector: 'app-formulario-plan',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './formulario.html',
  styleUrl: './formulario.scss',
})
export class FormularioPlan {

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(PlataformaService);
  private readonly avisos = inject(AvisoService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly ciclos = CICLOS;

  private readonly idTexto = this.ruta.snapshot.paramMap.get('id');
  protected readonly id = this.idTexto ? Number(this.idTexto) : null;
  protected readonly esNuevo = this.id === null;

  protected readonly grupos = signal<Grupo[]>([]);
  protected readonly marcados = signal<ReadonlySet<string>>(new Set());
  protected readonly cargando = signal(true);
  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly totalModulos = computed(() =>
    this.grupos().reduce((n, g) => n + g.modulos.length, 0));

  protected readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(60)]],
    slug: ['', [Validators.maxLength(40), Validators.pattern(/^[a-z0-9]+(-[a-z0-9]+)*$/)]],
    precio: [0, [Validators.required, Validators.min(0)]],
    ciclo: ['mensual' as Ciclo, Validators.required],
    maxUsuarios: ['' as string | number],
    orden: [0, [Validators.required, Validators.min(0)]],
    descripcion: ['', Validators.maxLength(255)],
    activo: [true],
  });

  constructor() {
    if (this.esNuevo) {
      this.formulario.controls.slug.addValidators(Validators.required);
    } else {
      this.formulario.controls.slug.disable();
    }

    forkJoin({
      catalogo: this.api.catalogoDeModulos(),
      plan: this.id === null ? of(null) : this.api.plan(this.id),
    }).subscribe({
      next: ({ catalogo, plan }) => {
        this.grupos.set(this.agrupar(catalogo));
        if (plan) {
          this.formulario.reset({
            nombre: plan.nombre,
            slug: plan.slug,
            precio: plan.precio,
            ciclo: plan.ciclo,
            maxUsuarios: plan.maxUsuarios ?? '',
            orden: plan.orden,
            descripcion: plan.descripcion ?? '',
            activo: plan.activo,
          });
          this.marcados.set(new Set(plan.modulos));
        } else {
          // Un plan nuevo arranca con el núcleo: es lo que necesita cualquier negocio.
          this.marcados.set(new Set(catalogo.filter((m) => m.nucleo).map((m) => m.slug)));
        }
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.status === 404 ? 'No se encontró el plan.'
                                        : mensajeDeError(e, 'No se pudo cargar el plan.'));
        this.cargando.set(false);
      },
    });
  }

  private agrupar(catalogo: ModuloCatalogo[]): Grupo[] {
    const grupos: Grupo[] = [];
    for (const m of catalogo) {
      let g = grupos.find((x) => x.nombre === m.grupo);
      if (!g) {
        g = { nombre: m.grupo, modulos: [] };
        grupos.push(g);
      }
      g.modulos.push(m);
    }
    return grupos;
  }

  protected invalido(campo: string): boolean {
    const control = this.formulario.get(campo);
    return !!control && control.touched && control.invalid;
  }

  alternar(slug: string): void {
    this.marcados.update((actual) => {
      const nuevo = new Set(actual);
      if (nuevo.has(slug)) {
        nuevo.delete(slug);
      } else {
        nuevo.add(slug);
      }
      return nuevo;
    });
  }

  todos(): void {
    this.marcados.set(new Set(this.grupos().flatMap((g) => g.modulos.map((m) => m.slug))));
  }

  ninguno(): void {
    this.marcados.set(new Set());
  }

  guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    if (this.marcados().size === 0) {
      this.error.set('Un plan tiene que incluir al menos un módulo.');
      return;
    }

    this.guardando.set(true);
    this.error.set(null);

    const v = this.formulario.getRawValue();
    const max = String(v.maxUsuarios).trim();
    const datos = {
      nombre: v.nombre.trim(),
      slug: this.esNuevo ? v.slug.trim() : null,
      precio: Number(v.precio),
      ciclo: v.ciclo,
      descripcion: v.descripcion.trim() || null,
      maxUsuarios: max === '' ? null : Number(max),
      orden: Number(v.orden),
      activo: v.activo,
      modulos: [...this.marcados()],
    };

    const peticion = this.id === null
      ? this.api.crearPlan(datos)
      : this.api.actualizarPlan(this.id, datos);

    peticion.subscribe({
      next: (plan) => {
        this.avisos.exito(this.esNuevo ? `Se creó el plan «${plan.nombre}».`
                                       : `Se guardó el plan «${plan.nombre}».`);
        this.router.navigate(['/admin/planes']);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeError(e, 'No se pudo guardar el plan.'));
        this.guardando.set(false);
      },
    });
  }
}
