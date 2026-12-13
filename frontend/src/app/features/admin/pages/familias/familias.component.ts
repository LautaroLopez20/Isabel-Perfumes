import { Component, OnInit, inject, signal } from '@angular/core';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PrimeTemplate } from 'primeng/api';
import { TableModule } from 'primeng/table';
import { Familia } from '../../../../core/models/familia.model';
import { FamiliaAdminService } from '../../../../core/services/familia-admin.service';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ConfirmService } from '../../../../shared/services/confirm.service';
import { ToastService } from '../../../../shared/services/toast.service';

/** Alta de familia olfativa. */
type CreateForm = FormGroup<{ nombre: FormControl<string> }>;

/** Renombrado en línea de una fila. */
type RenameForm = FormGroup<{ nombre: FormControl<string> }>;

/**
 * Familias olfativas del panel (/admin/familias): alta, renombrado y
 * borrado con confirmación. El backend responde 409 si la familia está en
 * uso por perfumes o si el nombre ya existe.
 */
@Component({
  selector: 'app-admin-familias',
  templateUrl: './familias.component.html',
  styleUrl: './familias.component.scss',
  imports: [ReactiveFormsModule, RouterLink, TableModule, PrimeTemplate],
})
export class FamiliasComponent implements OnInit {
  private readonly familiasService = inject(FamiliaAdminService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  readonly familias = signal<Familia[]>([]);
  readonly loading = signal(false);
  readonly loadError = signal<string | null>(null);
  /** Estados de carga por operación (nada que ver el uno con el otro). */
  readonly creating = signal(false);
  readonly renaming = signal(false);
  readonly removing = signal(false);

  /** Fila en modo edición, o null cuando ninguna se está renombrando. */
  readonly editingId = signal<number | null>(null);
  readonly renameError = signal<string | null>(null);
  readonly createError = signal<string | null>(null);

  readonly createForm: CreateForm = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  readonly renameForm: RenameForm = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.familiasService.list().subscribe({
      next: (familias) => {
        this.familias.set(familias);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loadError.set(
          extractApiError(err, 'No se pudieron cargar las familias olfativas.'),
        );
        this.loading.set(false);
      },
    });
  }

  // Alta

  create(): void {
    if (this.creating()) {
      return;
    }
    const nombre = this.createForm.controls.nombre.value.trim();
    if (nombre === '') {
      this.createForm.controls.nombre.markAsTouched();
      return;
    }
    if (this.exists(nombre)) {
      this.createError.set('Ya existe una familia olfativa con ese nombre.');
      return;
    }

    this.creating.set(true);
    this.createError.set(null);
    this.familiasService.create({ nombre }).subscribe({
      next: () => {
        this.creating.set(false);
        this.createForm.reset({ nombre: '' });
        this.toast.success('Familia olfativa creada.');
        this.load();
      },
      error: (err: unknown) => {
        this.creating.set(false);
        this.createError.set(
          extractApiError(err, 'No se pudo crear la familia olfativa.'),
        );
      },
    });
  }

  // Renombrar

  startRename(familia: Familia): void {
    this.renameError.set(null);
    this.renameForm.setValue({ nombre: familia.nombre });
    this.editingId.set(familia.id);
  }

  cancelRename(): void {
    this.editingId.set(null);
    this.renameError.set(null);
    this.renameForm.reset({ nombre: '' });
  }

  saveRename(familia: Familia): void {
    if (this.renaming()) {
      return;
    }
    const nombre = this.renameForm.controls.nombre.value.trim();
    if (nombre === '') {
      this.renameForm.controls.nombre.markAsTouched();
      return;
    }
    if (nombre === familia.nombre) {
      this.cancelRename();
      return;
    }
    if (this.exists(nombre, familia.id)) {
      this.renameError.set('Ya existe otra familia olfativa con ese nombre.');
      return;
    }

    this.renaming.set(true);
    this.renameError.set(null);
    this.familiasService.update(familia.id, { nombre }).subscribe({
      next: () => {
        this.renaming.set(false);
        this.cancelRename();
        this.toast.success('Familia olfativa renombrada.');
        this.load();
      },
      error: (err: unknown) => {
        this.renaming.set(false);
        this.renameError.set(
          extractApiError(err, 'No se pudo renombrar la familia olfativa.'),
        );
      },
    });
  }

  // Borrado

  async remove(familia: Familia): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Eliminar familia',
      message: `¿Eliminar la familia olfativa "${familia.nombre}"? Solo se puede si ningún perfume la usa.`,
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
      danger: true,
    });
    if (!confirmed) {
      return;
    }

    this.removing.set(true);
    this.familiasService.remove(familia.id).subscribe({
      next: () => {
        this.removing.set(false);
        if (this.editingId() === familia.id) {
          this.cancelRename();
        }
        this.toast.success('Familia olfativa eliminada.');
        this.load();
      },
      error: (err: unknown) => {
        this.removing.set(false);
        // 409: la familia está en uso por uno o más perfumes.
        this.toast.error(
          extractApiError(
            err,
            'No se puede eliminar: la familia está en uso por uno o más perfumes.',
          ),
        );
      },
    });
  }

  /** Comprobación previa del nombre (el backend también valida en 409). */
  private exists(nombre: string, exceptId: number | null = null): boolean {
    const lower = nombre.toLowerCase();
    return this.familias().some(
      (f) => f.id !== exceptId && f.nombre.toLowerCase() === lower,
    );
  }
}
