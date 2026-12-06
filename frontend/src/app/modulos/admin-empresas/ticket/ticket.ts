import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { PlataformaService } from '../../../core/api/plataforma.service';
import { Ticket, fechaCorta, nombreDeMetodo } from '../../../core/modelos/plataforma.modelos';
import { mensajeDeError } from '../mensajes';

/**
 * Ticket de una suscripción, listo para imprimir o guardar como PDF y
 * enviárselo al cliente.
 *
 * <p>Vive fuera del layout para que la hoja impresa no lleve el menú.
 */
@Component({
  selector: 'app-ticket-suscripcion',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './ticket.html',
  styleUrl: './ticket.scss',
})
export class TicketSuscripcion {

  private readonly api = inject(PlataformaService);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly ticket = signal<Ticket | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly fecha = fechaCorta;
  protected readonly metodo = nombreDeMetodo;

  constructor() {
    const id = Number(this.ruta.snapshot.paramMap.get('id'));
    this.api.ticket(id).subscribe({
      next: (t) => this.ticket.set(t),
      error: (e: HttpErrorResponse) =>
        this.error.set(e.status === 404 ? 'No se encontró la suscripción.'
                                        : mensajeDeError(e, 'No se pudo cargar el ticket.')),
    });
  }

  imprimir(): void {
    window.print();
  }

  protected unidad(unidad: string, cantidad: number): string {
    const nombres: Record<string, [string, string]> = {
      dias: ['día', 'días'], meses: ['mes', 'meses'], anios: ['año', 'años'],
    };
    const [uno, varios] = nombres[unidad] ?? [unidad, unidad];
    return cantidad === 1 ? uno : varios;
  }
}
