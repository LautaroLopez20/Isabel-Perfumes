import { Component, OnInit, inject, signal } from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  Configuracion,
  ConfiguracionUpdate,
} from '../../../../core/models/configuracion.model';
import { ConfiguracionAdminService } from '../../../../core/services/configuracion-admin.service';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ToastService } from '../../../../shared/services/toast.service';

/** Los 8 campos globales, siempre como string (vacío = sin valor). */
type ConfiguracionForm = FormGroup<{
  whatsapp: FormControl<string>;
  instagram: FormControl<string>;
  direccion: FormControl<string>;
  horarios: FormControl<string>;
  textoRetiro: FormControl<string>;
  heroTitulo: FormControl<string>;
  heroSubtitulo: FormControl<string>;
  sobreTexto: FormControl<string>;
}>;

/**
 * Configuración global (/admin/configuracion).
 * El PUT hace merge en el backend: un campo vacío llega como "" y limpia el
 * valor guardado; todos los campos se envían con lo que está en el formulario.
 */
@Component({
  selector: 'app-admin-configuracion',
  templateUrl: './configuracion.component.html',
  styleUrl: './configuracion.component.scss',
  imports: [ReactiveFormsModule, RouterLink],
})
export class ConfiguracionComponent implements OnInit {
  private readonly configuracion = inject(ConfiguracionAdminService);
  private readonly toast = inject(ToastService);

  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly serverError = signal<string | null>(null);

  /** Valores del formulario tal como vinieron del servidor al cargar. */
  readonly formOriginal = signal<any>(null);

  readonly form: ConfiguracionForm = new FormGroup({
    whatsapp: new FormControl('', { nonNullable: true }),
    instagram: new FormControl('', { nonNullable: true }),
    direccion: new FormControl('', { nonNullable: true }),
    horarios: new FormControl('', { nonNullable: true }),
    textoRetiro: new FormControl('', { nonNullable: true }),
    heroTitulo: new FormControl('', { nonNullable: true }),
    heroSubtitulo: new FormControl('', { nonNullable: true }),
    sobreTexto: new FormControl('', { nonNullable: true }),
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.configuracion.get().subscribe({
      next: (config) => {
        this.patch(config);
        this.formOriginal.set(this.form.getRawValue());
        this.form.markAsPristine();
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loadError.set(
          extractApiError(err, 'No se pudo cargar la configuración.'),
        );
        this.loading.set(false);
      },
    });
  }

  discardChanges(): void {
    const current = this.formOriginal();
    if (current) {
      this.form.patchValue(current);
      this.form.markAsPristine();
    }
  }

  onSubmit(): void {
    if (this.saving()) {
      return;
    }
    this.saving.set(true);
    this.serverError.set(null);

    const value = this.form.getRawValue();
    const request: ConfiguracionUpdate = {
      whatsapp: value.whatsapp.trim(),
      instagram: value.instagram.trim(),
      direccion: value.direccion.trim(),
      horarios: value.horarios.trim(),
      textoRetiro: value.textoRetiro.trim(),
      heroTitulo: value.heroTitulo.trim(),
      heroSubtitulo: value.heroSubtitulo.trim(),
      sobreTexto: value.sobreTexto.trim(),
    };

    this.configuracion.update(request).subscribe({
      next: (config) => {
        this.patch(config);
        this.form.markAsPristine();
        this.saving.set(false);
        this.toast.success('Configuración guardada.');
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.serverError.set(
          extractApiError(err, 'No se pudo guardar la configuración.'),
        );
      },
    });
  }

  private patch(config: Configuracion): void {
    this.form.patchValue({
      whatsapp: config.whatsapp ?? '',
      instagram: config.instagram ?? '',
      direccion: config.direccion ?? '',
      horarios: config.horarios ?? '',
      textoRetiro: config.textoRetiro ?? '',
      heroTitulo: config.heroTitulo ?? '',
      heroSubtitulo: config.heroSubtitulo ?? '',
      sobreTexto: config.sobreTexto ?? '',
    });
  }
}
