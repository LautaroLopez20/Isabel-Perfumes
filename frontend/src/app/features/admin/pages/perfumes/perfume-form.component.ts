import { Component, OnInit, inject, signal } from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Familia } from '../../../../core/models/familia.model';
import {
  Concentracion,
  Genero,
  PerfumeRequest,
} from '../../../../core/models/perfume.model';
import { FamiliaAdminService } from '../../../../core/services/familia-admin.service';
import { PerfumeAdminService } from '../../../../core/services/perfume-admin.service';
import { formatArs } from '../../../../core/utils/format.util';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ToastService } from '../../../../shared/services/toast.service';

/** Formulario tipado de alta/edición de perfume. */
type PerfumeForm = FormGroup<{
  nombre: FormControl<string>;
  marca: FormControl<string>;
  replica: FormControl<boolean>;
  descripcion: FormControl<string>;
  familiaId: FormControl<number | null>;
  genero: FormControl<Genero | null>;
  presentacionMl: FormControl<number | null>;
  concentracion: FormControl<Concentracion | null>;
  precio: FormControl<number | null>;
  precioOferta: FormControl<number | null>;
  stock: FormControl<number | null>;
  piramideOlfativa: FormControl<string>;
  destacado: FormControl<boolean>;
  nuevo: FormControl<boolean>;
}>;

/** Campos del formulario con mensaje de error propio. */
type FormField =
  | 'nombre'
  | 'marca'
  | 'familiaId'
  | 'genero'
  | 'presentacionMl'
  | 'precio'
  | 'precioOferta'
  | 'stock';

/** Mensajes en español por clave de validación (espejo del backend). */
const ERROR_MESSAGES: Record<FormField, Record<string, string>> = {
  nombre: { required: 'Ingresá el nombre del perfume.' },
  marca: { required: 'Ingresá la marca.' },
  familiaId: { required: 'Seleccioná una familia olfativa.' },
  genero: { required: 'Seleccioná el género.' },
  presentacionMl: {
    required: 'Ingresá la presentación en ml.',
    min: 'La presentación debe ser mayor a 0 ml.',
    pattern: 'La presentación debe ser un número entero.',
  },
  precio: {
    required: 'Ingresá el precio.',
    min: 'El precio no puede ser negativo.',
  },
  precioOferta: {
    min: 'El precio de oferta no puede ser negativo.',
  },
  stock: {
    required: 'Ingresá el stock.',
    min: 'El stock no puede ser negativo.',
    pattern: 'El stock debe ser un número entero.',
  },
};

/**
 * Formulario de perfume (/admin/perfumes/nuevo y /admin/perfumes/:id/editar).
 * Valida en el cliente lo mismo que el backend (400/409) y muestra los
 * mensajes del servidor en un alert del formulario.
 */
@Component({
  selector: 'app-admin-perfume-form',
  templateUrl: './perfume-form.component.html',
  styleUrl: './perfume-form.component.scss',
  imports: [ReactiveFormsModule, RouterLink],
})
export class PerfumeFormComponent implements OnInit {
  private readonly perfumes = inject(PerfumeAdminService);
  private readonly familiasApi = inject(FamiliaAdminService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  private readonly idParam = this.route.snapshot.paramMap.get('id');

  /** null => alta; número => edición. */
  readonly perfumeId: number | null =
    this.idParam != null && /^\d+$/.test(this.idParam)
      ? Number(this.idParam)
      : null;
  readonly isEdit = this.idParam != null;

  readonly familias = signal<Familia[]>([]);
  readonly loadingFamilias = signal(false);
  readonly loadingData = signal(false);
  readonly saving = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly serverError = signal<string | null>(null);

  readonly generoOptions: { label: string; value: Genero }[] = [
    { label: 'Hombre', value: 'HOMBRE' },
    { label: 'Mujer', value: 'MUJER' },
    { label: 'Unisex', value: 'UNISEX' },
  ];
  readonly concentracionOptions: {
    label: string;
    value: Concentracion | null;
  }[] = [
    { label: 'Sin concentración', value: null },
    { label: 'EDT — Eau de Toilette', value: 'EDT' },
    { label: 'EDP — Eau de Parfum', value: 'EDP' },
    { label: 'PARFUM', value: 'PARFUM' },
  ];

  readonly form: PerfumeForm = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    marca: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    replica: new FormControl(false, { nonNullable: true }),
    descripcion: new FormControl('', { nonNullable: true }),
    familiaId: new FormControl<number | null>(null, {
      validators: [Validators.required],
    }),
    genero: new FormControl<Genero | null>(null, {
      validators: [Validators.required],
    }),
    presentacionMl: new FormControl<number | null>(null, {
      validators: [
        Validators.required,
        Validators.min(1),
        Validators.pattern(/^\d+$/),
      ],
    }),
    concentracion: new FormControl<Concentracion | null>(null),
    precio: new FormControl<number | null>(null, {
      validators: [Validators.required, Validators.min(0)],
    }),
    precioOferta: new FormControl<number | null>(null, {
      validators: [Validators.min(0)],
    }),
    stock: new FormControl<number | null>(null, {
      validators: [
        Validators.required,
        Validators.min(0),
        Validators.pattern(/^\d+$/),
      ],
    }),
    piramideOlfativa: new FormControl('', { nonNullable: true }),
    destacado: new FormControl(false, { nonNullable: true }),
    nuevo: new FormControl(false, { nonNullable: true }),
  });

  ngOnInit(): void {
    this.loadFamilias();
    if (this.isEdit) {
      this.loadPerfume();
    }
  }

  /** true si el control está inválido y ya fue tocado/editado. */
  invalid(field: FormField): boolean {
    const control = this.form.controls[field];
    return control.invalid && (control.touched || control.dirty);
  }

  /** Primer mensaje en español del error del campo, o null. */
  errorMessage(field: FormField): string | null {
    if (!this.invalid(field)) {
      return null;
    }
    const errors = this.form.controls[field].errors;
    if (!errors) {
      return null;
    }
    const messages = ERROR_MESSAGES[field];
    for (const key of Object.keys(errors)) {
      const message = messages[key];
      if (message) {
        return message;
      }
    }
    return null;
  }

  /** Regla de negocio: precio de oferta (si existe) < precio. */
  ofertaInvalid(): boolean {
    const precio = this.form.controls.precio.value;
    const oferta = this.form.controls.precioOferta.value;
    if (precio == null || oferta == null) {
      return false;
    }
    return oferta >= precio;
  }

  ofertaError(): string | null {
    const controls = this.form.controls;
    const touched = controls.precio.touched || controls.precioOferta.touched;
    return this.ofertaInvalid() && touched
      ? 'El precio de oferta debe ser menor al precio.'
      : null;
  }

  /** Vista previa del precio en ARS ($15.000). */
  precioHint(): string | null {
    const precio = this.form.controls.precio.value;
    if (precio == null || precio <= 0) {
      return null;
    }
    return formatArs(precio);
  }

  cancel(): void {
    void this.router.navigate(['/admin/perfumes']);
  }

  onSubmit(): void {
    if (this.saving()) {
      return;
    }
    if (this.form.invalid || this.ofertaInvalid()) {
      this.form.markAllAsTouched();
      return;
    }

    this.saving.set(true);
    this.serverError.set(null);
    const request = this.buildRequest();
    const editId = this.perfumeId;
    const operation$ =
      this.isEdit && editId != null
        ? this.perfumes.update(editId, request)
        : this.perfumes.create(request);

    operation$.subscribe({
      next: (perfume) => {
        this.saving.set(false);
        if (this.isEdit) {
          this.toast.success('Perfume actualizado.');
          void this.router.navigate(['/admin/perfumes']);
        } else {
          // El alta guía directo a la carga de fotos (SPEC, regla 11).
          this.toast.success('Perfume creado. Ya podés agregar sus fotos.');
          void this.router.navigate(['/admin/perfumes', perfume.id, 'fotos']);
        }
      },
      error: (err: unknown) => {
        this.saving.set(false);
        // 400 (validación) y 409 (duplicado) llegan con { status, mensaje }.
        this.serverError.set(extractApiError(err));
      },
    });
  }

  private buildRequest(): PerfumeRequest {
    const value = this.form.getRawValue();
    return {
      nombre: value.nombre.trim(),
      marca: value.marca.trim(),
      replica: value.replica,
      descripcion: value.descripcion.trim() || null,
      familiaId: value.familiaId as number,
      genero: value.genero as Genero,
      presentacionMl: value.presentacionMl as number,
      concentracion: value.concentracion,
      precio: value.precio as number,
      precioOferta: value.precioOferta,
      stock: value.stock as number,
      destacado: value.destacado,
      nuevo: value.nuevo,
      piramideOlfativa: value.piramideOlfativa.trim() || null,
    };
  }

  private loadFamilias(): void {
    this.loadingFamilias.set(true);
    this.familiasApi.list().subscribe({
      next: (familias) => {
        this.familias.set(familias);
        this.loadingFamilias.set(false);
      },
      error: (err: unknown) => {
        this.loadingFamilias.set(false);
        this.toast.error(
          extractApiError(err, 'No se pudieron cargar las familias olfativas.'),
        );
      },
    });
  }

  private loadPerfume(): void {
    if (this.perfumeId == null) {
      this.loadError.set('Perfume no encontrado.');
      return;
    }
    this.loadingData.set(true);
    this.perfumes.get(this.perfumeId).subscribe({
      next: (perfume) => {
        this.form.patchValue({
          nombre: perfume.nombre,
          marca: perfume.marca,
          replica: perfume.replica,
          descripcion: perfume.descripcion ?? '',
          familiaId: perfume.familiaId,
          genero: perfume.genero,
          presentacionMl: perfume.presentacionMl,
          concentracion: perfume.concentracion,
          precio: perfume.precio,
          precioOferta: perfume.precioOferta,
          stock: perfume.stock,
          piramideOlfativa: perfume.piramideOlfativa ?? '',
          destacado: perfume.destacado,
          nuevo: perfume.nuevo,
        });
        this.form.markAsPristine();
        this.loadingData.set(false);
      },
      error: (err: unknown) => {
        this.loadError.set(
          extractApiError(err, 'No se pudo cargar el perfume.'),
        );
        this.loadingData.set(false);
      },
    });
  }
}
