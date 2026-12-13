import { TestBed } from '@angular/core/testing';
import { Observable, Subject } from 'rxjs';
import {
  ImportRow,
  ImportRowData,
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

describe('ImportExportComponent', () => {
  let component: ImportExportComponent;
  let previews: Map<string, Subject<ImportRow[]>>;
  let transfer: {
    preview: (file: File) => Observable<ImportRow[]>;
  };

  beforeEach(() => {
    previews = new Map();
    transfer = {
      preview: vi.fn((file: File) => {
        const subject = new Subject<ImportRow[]>();
        previews.set(file.name, subject);
        return subject.asObservable();
      }),
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: TransferAdminService, useValue: transfer },
        {
          provide: ToastService,
          useValue: { success: vi.fn(), error: vi.fn(), info: vi.fn() },
        },
        { provide: ConfirmService, useValue: { confirm: vi.fn() } },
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
});
