import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import {
  ExportedFile,
  ImportCommitResponse,
} from '../models/transfer.model';
import { TransferAdminService } from './transfer-admin.service';

function catalogFile(): File {
  const json = JSON.stringify([
    {
      nombre: 'Sauvage',
      marca: 'Dior',
      presentacion_ml: 100,
      precio: 185000,
      stock: 3,
    },
  ]);
  return new File([json], 'catalogo.json', { type: 'application/json' });
}

function formDataFile(request: { body: unknown }): FormData {
  expect(request.body).toBeInstanceOf(FormData);
  return request.body as FormData;
}

describe('TransferAdminService', () => {
  let service: TransferAdminService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TransferAdminService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('posts the file as multipart field "file" to the preview endpoint', () => {
    const file = catalogFile();
    service.preview(file).subscribe();

    const request = httpMock.expectOne('/api/admin/import/preview');
    expect(request.request.method).toBe('POST');

    const data = formDataFile(request.request);
    const sent = data.get('file');
    expect(sent).toBeInstanceOf(File);
    expect((sent as File).name).toBe('catalogo.json');
    expect((sent as File).size).toBeGreaterThan(0);

    request.flush([]);
  });

  it('posts the file as multipart field "file" to the commit endpoint', () => {
    const file = catalogFile();
    let response: ImportCommitResponse | undefined;
    service.commit(file).subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/admin/import/commit');
    expect(request.request.method).toBe('POST');

    const data = formDataFile(request.request);
    expect((data.get('file') as File).name).toBe('catalogo.json');

    request.flush({ creados: 1, actualizados: 0, errores: [] });
    expect(response).toEqual({ creados: 1, actualizados: 0, errores: [] });
  });

  it('downloads the export as a blob and takes the filename from Content-Disposition', () => {
    let exported: ExportedFile | undefined;
    service.exportCatalog('csv').subscribe((file) => {
      exported = file;
    });

    const request = httpMock.expectOne(
      (req) =>
        req.url === '/api/admin/export' && req.params.get('format') === 'csv',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');

    const blob = new Blob(['id,nombre\n1,Sauvage'], {
      type: 'text/csv',
    });
    request.flush(blob, {
      headers: {
        'Content-Disposition':
          'attachment; filename="perfumes-2026-12-13.csv"',
      },
    });

    expect(exported?.filename).toBe('perfumes-2026-12-13.csv');
    expect(exported?.blob.size).toBe(blob.size);
    expect(exported?.blob.type).toBe('text/csv');
  });

  it('falls back to perfumes.<format> when Content-Disposition has no filename', () => {
    let exported: ExportedFile | undefined;
    service.exportCatalog('json').subscribe((file) => {
      exported = file;
    });

    const request = httpMock.expectOne(
      (req) =>
        req.url === '/api/admin/export' && req.params.get('format') === 'json',
    );
    request.flush(new Blob(['[]'], { type: 'application/json' }));

    expect(exported?.filename).toBe('perfumes.json');
  });
});
