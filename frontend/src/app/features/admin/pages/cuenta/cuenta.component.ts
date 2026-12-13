import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../../../../core/models/api-error.model';
import { AuthService } from '../../../../core/services/auth.service';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ToastService } from '../../../../shared/services/toast.service';

/** Confirmación de la nueva contraseña (validación cruzada del grupo). */
function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const nueva = group.get('newPassword')?.value as string | undefined;
  const confirmacion = group.get('confirmPassword')?.value as string | undefined;
  if (!nueva || !confirmacion) {
    // El "obligatorio" lo valida cada campo por separado.
    return null;
  }
  return nueva === confirmacion ? null : { passwordMismatch: true };
}

type PasswordForm = FormGroup<{
  currentPassword: FormControl<string>;
  newPassword: FormControl<string>;
  confirmPassword: FormControl<string>;
}>;

/**
 * Cuenta del administrador (/admin/cuenta): cambio de contraseña.
 * Un 401 con "La contraseña actual es incorrecta" se muestra en el
 * formulario; si la sesión venció de verdad, se cierra y se vuelve al login.
 */
@Component({
  selector: 'app-admin-cuenta',
  templateUrl: './cuenta.component.html',
  styleUrl: './cuenta.component.scss',
  imports: [ReactiveFormsModule, RouterLink],
})
export class CuentaComponent {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly saving = signal(false);
  readonly serverError = signal<string | null>(null);

  readonly form: PasswordForm = new FormGroup(
    {
      currentPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
      newPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8)],
      }),
      confirmPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
    },
    { validators: [passwordsMatch] },
  );

  /** true si el campo está inválido y ya fue tocado. */
  invalid(field: 'currentPassword' | 'newPassword' | 'confirmPassword'): boolean {
    const control = this.form.controls[field];
    return control.invalid && (control.touched || control.dirty);
  }

  /** Mensaje en español del error del campo, o null. */
  errorMessage(field: 'currentPassword' | 'newPassword' | 'confirmPassword'): string | null {
    if (!this.invalid(field)) {
      return null;
    }
    const errors = this.form.controls[field].errors;
    if (!errors) {
      return null;
    }
    if (field === 'newPassword') {
      if (errors['minlength']) {
        return 'La nueva contraseña debe tener al menos 8 caracteres.';
      }
      return 'Ingresá la nueva contraseña.';
    }
    return 'Ingresá la contraseña.';
  }

  /** Error de confirmación (validación cruzada del grupo). */
  mismatchError(): string | null {
    const controls = this.form.controls;
    const touched = controls.confirmPassword.touched || controls.confirmPassword.dirty;
    return this.form.errors?.['passwordMismatch'] && touched
      ? 'Las contraseñas no coinciden.'
      : null;
  }

  onSubmit(): void {
    if (this.saving()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving.set(true);
    this.serverError.set(null);
    const value = this.form.getRawValue();

    this.auth
      .changePassword({
        currentPassword: value.currentPassword,
        newPassword: value.newPassword,
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.form.reset({
            currentPassword: '',
            newPassword: '',
            confirmPassword: '',
          });
          this.toast.success('Contraseña actualizada.');
        },
        error: (err: unknown) => {
          this.saving.set(false);
          if (this.isSessionExpired(err)) {
            this.auth.endSession();
            void this.router.navigate(['/admin/login']);
            return;
          }
          this.serverError.set(
            extractApiError(err, 'No se pudo cambiar la contraseña.'),
          );
        },
      });
  }

  /**
   * El interceptor excluye /api/auth/password: un 401 puede ser la
   * contraseña actual incorrecta (se muestra en pantalla) o una sesión
   * vencida (se cierra la sesión acá).
   *
   * Esta función es robusta: comprueba status 401 y distingue mensaje de
   * "sesión vencida" de "contraseña actual incorrecta". Sólo cierra sesión
   * cuando el mensaje indica que la autenticación es requerida, no cuando
   * el error es por contraseña erronea.
   */
  private isSessionExpired(err: unknown): boolean {
    if (!(err instanceof HttpErrorResponse) || err.status !== 401) {
      return false;
    }
    const body = err.error as ApiError | null | undefined;
    // Mensaje de sesión vencida: cerrar sesión
    if (body?.mensaje === 'Se requiere autenticación') {
      return true;
    }
    // Si el mensaje hace referencia a la contraseña, no cerrar sesión
    // (el interceptor ya excluía /api/auth/password, pero esta es una
    // defensa adicional por si el error llega directo).
    if (body?.mensaje && /contraseña|actual|incorrecta/i.test(body.mensaje)) {
      return false;
    }
    // Fallback: para seguridad, no cerrar sesión ante un 401 desconocido
    // cuando estamos en el cambio de contraseña.
    return false;
  }
}
