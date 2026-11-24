import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../core/auth/auth.service';
import { ProblemDetail } from '../../core/modelos/auth.modelos';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {

  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);

  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);
  readonly verPassword = signal(false);

  /** El interceptor añade ?expirada=1 al cerrar sesión por un 401. */
  readonly sesionExpirada = signal(
    this.ruta.snapshot.queryParamMap.get('expirada') === '1',
  );

  readonly formulario = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  alternarPassword(): void {
    this.verPassword.update((v) => !v);
  }

  enviar(): void {
    this.error.set(null);
    this.sesionExpirada.set(false);

    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.enviando.set(true);

    this.auth.login(this.formulario.getRawValue()).subscribe({
      next: () => {
        const destino = this.ruta.snapshot.queryParamMap.get('destino');
        this.router.navigateByUrl(destino ?? '/inicio');
      },
      error: (e: HttpErrorResponse) => {
        this.enviando.set(false);
        this.error.set(this.mensajeDeError(e));
      },
    });
  }

  private mensajeDeError(e: HttpErrorResponse): string {
    if (e.status === 0) {
      return 'No se pudo contactar al servidor. Intenta de nuevo en unos minutos.';
    }
    const problema = e.error as ProblemDetail | undefined;
    return problema?.detail ?? 'No se pudo iniciar sesión. Inténtalo de nuevo.';
  }
}
