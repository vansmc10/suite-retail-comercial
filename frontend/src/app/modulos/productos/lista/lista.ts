import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeCarga } from '../../../core/ui/mensajes';
import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AvisoService } from '../../../core/ui/aviso.service';
import { ProductoService } from '../../../core/api/producto.service';
import { MenuService } from '../../../core/api/menu.service';
import { AuthService } from '../../../core/auth/auth.service';
import { Icono } from '../../../core/ui/icono';
import { ProductoResumen, Opcion } from '../../../core/modelos/producto.modelos';

/**
 * Listado de productos.
 *
 * El estado vive en señales y cada cambio de filtro vuelve a pedir la página
 * al servidor. No se filtra en el navegador: con un catálogo de miles de
 * artículos, traérselo entero para filtrarlo aquí sería lento y, con el
 * tiempo, insostenible.
 */
@Component({
  selector: 'app-lista-productos',
  imports: [FormsModule, RouterLink, DecimalPipe, Icono],
  templateUrl: './lista.html',
  styleUrl: './lista.scss',
})
export class ListaProductos {

  private readonly api = inject(ProductoService);
  private readonly avisos = inject(AvisoService);
  private readonly menu = inject(MenuService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly productos = signal<ProductoResumen[]>([]);
  protected readonly categorias = signal<Opcion[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly total = signal(0);
  /** Falso mientras no haya un conteo válido (al iniciar o si falla la carga). */
  protected readonly totalConocido = signal(false);
  protected readonly pagina = signal(0);
  protected readonly totalPaginas = signal(0);
  protected readonly tamano = 20;

  /** Cuántos productos están bajo mínimo, para el aviso de la cabecera. */
  protected readonly porReponer = signal(0);

  protected texto = '';
  protected categoriaId: number | null = null;
  protected soloBajoMinimo = false;

  /** Símbolo de moneda de la empresa; en Perú, S/. Va en la cabecera de
   *  columna y no en cada celda: repetirlo quince veces no informa de nada. */
  protected readonly moneda = computed(() => this.auth.empresa()?.simboloMoneda ?? '');

  protected readonly desde = computed(() => this.pagina() * this.tamano + 1);
  protected readonly hasta = computed(() =>
    Math.min((this.pagina() + 1) * this.tamano, this.total()));

  /**
   * Permisos sobre este módulo, para no ofrecer botones que darían 403.
   * Si el menú aún no cargó, se asume que no puede: es preferible esconder
   * de más un instante que enseñar un botón que falla.
   */
  protected readonly permisos = computed(() => {
    const modulos = this.menu.grupos().flatMap((g) => g.modulos);
    return modulos.find((m) => m.slug === 'productos')?.permisos
        ?? { leer: false, crear: false, editar: false, anular: false };
  });

  private temporizador?: ReturnType<typeof setTimeout>;

  constructor() {
    // La pantalla de inicio enlaza aquí con ?bajoMinimo=true. Leerlo hace
    // que ese enlace llegue al listado ya filtrado, que es lo que espera
    // quien venía a ver qué reponer.
    this.soloBajoMinimo = this.ruta.snapshot.queryParamMap.get('bajoMinimo') === 'true';

    this.cargar();
    this.contarPorReponer();
    this.api.categorias().subscribe({
      next: (lista) => this.categorias.set(lista),
      error: () => undefined,
    });
  }

  protected hayFiltros(): boolean {
    return this.texto.trim() !== '' || this.categoriaId !== null || this.soloBajoMinimo;
  }

  /**
   * Margen sobre el precio de compra.
   *
   * Es el número por el que se abre esta pantalla —  cuánto deja cada
   * producto— y hasta ahora había que calcularlo de cabeza comparando dos
   * columnas. Se devuelve null cuando no hay precio de compra, porque
   * entonces el porcentaje no significa nada.
   */
  protected margen(producto: ProductoResumen): number | null {
    if (!producto.precioCompra || producto.precioCompra <= 0) return null;
    return ((producto.precioVenta - producto.precioCompra) / producto.precioCompra) * 100;
  }

  /**
   * Espera 300 ms desde la última tecla antes de consultar.
   *
   * Sin esto, escribir "azúcar" dispara seis peticiones y pinta los
   * resultados de "azúc" si esa respuesta llega la última.
   */
  alEscribir(): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => this.cargar(0), 300);
  }

  cargar(pagina = this.pagina()): void {
    this.cargando.set(true);
    this.error.set(null);

    this.api.listar({
      texto: this.texto,
      categoriaId: this.categoriaId,
      bajoMinimo: this.soloBajoMinimo,
      pagina,
      tamano: this.tamano,
    }).subscribe({
      next: (resultado) => {
        this.productos.set(resultado.content);
        this.total.set(resultado.totalElements);
        this.totalConocido.set(true);
        this.totalPaginas.set(resultado.totalPages);
        this.pagina.set(resultado.number);
        this.cargando.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(mensajeDeCarga(e, 'el listado de productos'));
        this.totalConocido.set(false);
        this.cargando.set(false);
      },
    });
  }

  /** Solo interesa el total, así que se pide una página de un elemento. */
  private contarPorReponer(): void {
    this.api.listar({ bajoMinimo: true, tamano: 1 }).subscribe({
      next: (r) => this.porReponer.set(r.totalElements),
      error: () => undefined,
    });
  }

  /** Pone y quita el filtro de reposición. Es un interruptor, no un
   *  camino de ida: quien lo activa para pedir al proveedor quiere volver
   *  al catálogo completo sin tener que limpiar todos los filtros. */
  alternarReponer(): void {
    this.soloBajoMinimo = !this.soloBajoMinimo;
    this.cargar(0);
  }

  limpiarFiltros(): void {
    this.texto = '';
    this.categoriaId = null;
    this.soloBajoMinimo = false;
    this.cargar(0);
  }

  anterior(): void {
    if (this.pagina() > 0) this.cargar(this.pagina() - 1);
  }

  siguiente(): void {
    if (this.pagina() + 1 < this.totalPaginas()) this.cargar(this.pagina() + 1);
  }

  editar(producto: ProductoResumen): void {
    if (this.permisos().editar) {
      this.router.navigate(['/productos', producto.id]);
    }
  }

  /**
   * Da de baja un producto.
   *
   * Se pide confirmación porque, aunque la baja es lógica y reversible en
   * base de datos, desde la aplicación no hay botón para deshacerla.
   */
  eliminar(producto: ProductoResumen, evento: Event): void {
    evento.stopPropagation();

    if (!confirm(`¿Dar de baja "${producto.nombre}"?\n\n`
               + 'Dejará de aparecer en el catálogo y no se podrá vender. '
               + 'Sus ventas anteriores no se tocan.')) {
      return;
    }

    this.api.eliminar(producto.id).subscribe({
      next: () => {
        this.avisos.exito(`Se dio de baja «${producto.nombre}».`);
        this.cargar();
        this.contarPorReponer();
      },
      error: () => this.error.set('No se pudo dar de baja el producto.'),
    });
  }
}
