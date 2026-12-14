import { TestBed } from '@angular/core/testing';
import { Observable, Subject, of } from 'rxjs';
import {
  ImportCommitResponse,
  ImportRow,
  ImportRowData,
  ImportRowEstado,
} from '../../../../core/models/transfer.model';
import { TransferAdminService } from '../../../../core/services/transfer-admin.service';
import { ConfirmService } from '../../../../shared/services/confirm.service';
import { ToastService } from '../../../../shared/services/toast.service';
import { ImportExportComponent } from './import-export.component';

function importRow(
  fila: number,
  nombre: string,
  marca: string,
  presentacionMl: number,
  precio: number,
): ImportRow {
  const datos: ImportRowData = {
    nombre,
    marca,
    presentacionMl,
    precio,
    stock: 4,
    familia: 'Amaderada',
  };
  return { fila, estado: 'CREAR', mensaje: '', datos };
}

function importRowWithEstado(
  estado: ImportRowEstado,
  fila: number,
  nombre: string,
): ImportRow {
  const datos: ImportRowData = {
    nombre,
    marca: 'Dior',
    presentacionMl: 100,
    precio: estado === 'ERROR' ? null : 185000,
    stock: 4,
    familia: 'Amaderada',
  };
  return {
    fila,
    estado,
    mensaje: estado === 'ERROR' ? 'Precio inválido' : '',
    datos,
  };
}

describe('ImportExportComponent', () => {
  let component: ImportExportComponent;
  let previews: Map<string, Subject<ImportRow[]>>;
  let transfer: {
    preview: (file: File) => Observable<ImportRow[]>;
    commit: (file: File) => Observable<ImportCommitResponse>;
  };
  let confirm: {
    confirm: (options: { header: string; message: string }) => Promise<boolean>;
  };
  let toast: {
    success: (message: string) => void;
    error: (message: string) => void;
    info: (message: string) => void;
  };

  beforeEach(() => {
    previews = new Map();
    transfer = {
      preview: vi.fn((file: File) => {
        const subject = new Subject<ImportRow[]>();
        previews.set(file.name, subject);
        return subject.asObservable();
      }),
      commit: vi.fn(() =>
        of<ImportCommitResponse>({ creados: 0, actualizados: 0, errores: [] }),
      ),
    };
    // Por defecto la confirmación se cancela; cada test la cambia.
    confirm = { confirm: vi.fn(() => Promise.resolve(false)) };
    toast = { success: vi.fn(), error: vi.fn(), info: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        { provide: TransferAdminService, useValue: transfer },
        { provide: ToastService, useValue: toast },
        { provide: ConfirmService, useValue: confirm },
      ],
    });
  });

  function selectFile(name: string): void {
    const file = new File(['{"nombre":"Sauvage"}'], name, {
      type: 'application/json',
    });
    component.onFileSelected({
      target: { files: [file], value: '' },
    } as unknown as Event);
  }

  /** Elige un archivo y resuelve su vista previa con las filas dadas. */
  function loadPreview(name: string, rows: ImportRow[]): void {
    selectFile(name);
    previews.get(name)!.next(rows);
  }

  beforeEach(() => {
    component = TestBed.runInInjectionContext(() => new ImportExportComponent());
  });

  it('shows the rows of the last selected file when an older preview responds later', () => {
    selectFile('catalogo-A.json');
    selectFile('catalogo-B.json');

    const rowsA = [importRow(1, 'Sauvage', 'Dior', 100, 185000)];
    const rowsB = [importRow(2, 'Bleu de Chanel', 'Chanel', 100, 210000)];

    // B responde primero (es el archivo que el admin tiene elegido).
    previews.get('catalogo-B.json')!.next(rowsB);
    expect(component.rows()).toEqual(rowsB);

    // A responde tarde: su suscripción debía haberse cancelado al elegir B.
    previews.get('catalogo-A.json')!.next(rowsA);

    expect(component.rows()).toEqual(rowsB);
    expect(component.file()?.name).toBe('catalogo-B.json');
  });

  it('resets the file and preview after a successful commit', async () => {
    loadPreview('catalogo.json', [
      importRow(1, 'Sauvage', 'Dior', 100, 185000),
      importRow(2, 'Bleu de Chanel', 'Chanel', 100, 210000),
    ]);
    vi.mocked(confirm.confirm).mockResolvedValue(true);
    vi.mocked(transfer.commit).mockReturnValue(
      of({ creados: 1, actualizados: 1, errores: [] }),
    );

    await component.confirmImport();

    expect(vi.mocked(transfer.commit)).toHaveBeenCalledTimes(1);
    expect(toast.success).toHaveBeenCalled();
    // Estado limpio: hay que volver a elegir un archivo antes de reimportar.
    expect(component.file()).toBeNull();
    expect(component.rows()).toEqual([]);
    expect(component.previewError()).toBeNull();
    expect(component.committing()).toBe(false);
    expect(component.commitResult()).toEqual({
      creados: 1,
      actualizados: 1,
      errores: [],
    });
  });

  it('does not commit when the confirmation is cancelled', async () => {
    const rows = [importRow(1, 'Sauvage', 'Dior', 100, 185000)];
    loadPreview('catalogo.json', rows);
    vi.mocked(confirm.confirm).mockResolvedValue(false);

    await component.confirmImport();

    expect(vi.mocked(confirm.confirm)).toHaveBeenCalledTimes(1);
    expect(vi.mocked(transfer.commit)).not.toHaveBeenCalled();
    // La vista previa sigue intacta para reintentar.
    expect(component.file()?.name).toBe('catalogo.json');
    expect(component.rows()).toEqual(rows);
    expect(component.commitResult()).toBeNull();
    expect(toast.success).not.toHaveBeenCalled();
  });

  it('disables commit when there are no valid rows', async () => {
    // Nota: se verifica vía `canCommit()` (la signal que alimenta
    // `[disabled]` en la plantilla) y el guard de `confirmImport()`, en vez
    // de renderizar la tabla PrimeNG, para que el test no dependa de la UI.
    component.rows.set([
      importRowWithEstado('ERROR', 3, 'Sin precio'),
      importRowWithEstado('ERROR', 4, 'Familia desconocida'),
    ]);

    expect(component.validRowCount()).toBe(0);
    expect(component.canCommit()).toBe(false);

    await component.confirmImport();

    expect(vi.mocked(confirm.confirm)).not.toHaveBeenCalled();
    expect(vi.mocked(transfer.commit)).not.toHaveBeenCalled();

    // Con al menos una fila válida el commit vuelve a estar disponible.
    component.rows.set([
      importRowWithEstado('ERROR', 3, 'Sin precio'),
      importRowWithEstado('CREAR', 4, 'Good Girl'),
    ]);
    expect(component.canCommit()).toBe(true);
  });

  it('counts create/update/error rows', () => {
    component.rows.set([
      importRow(1, 'Sauvage', 'Dior', 100, 185000), // CREAR
      importRowWithEstado('ACTUALIZAR', 2, 'Bleu de Chanel'),
      importRowWithEstado('ACTUALIZAR', 3, 'Good Girl'),
      importRowWithEstado('ERROR', 4, 'Sin precio'),
      importRowWithEstado('ERROR', 5, 'Familia desconocida'),
    ]);

    expect(component.counts()).toEqual({
      crear: 1,
      actualizar: 2,
      error: 2,
    });
    expect(component.validRowCount()).toBe(3);
    expect(component.canCommit()).toBe(true);
  });
});
