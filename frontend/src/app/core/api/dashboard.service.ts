import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { ResumenInicio } from '../modelos/dashboard.modelos';

/** Resumen de la pantalla de inicio. */
@Injectable({ providedIn: 'root' })
export class DashboardService {

  private readonly http = inject(HttpClient);

  resumen(): Observable<ResumenInicio> {
    return this.http.get<ResumenInicio>(`${environment.apiUrl}/dashboard`);
  }
}
