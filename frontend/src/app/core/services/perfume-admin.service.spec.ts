import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ImagenAdmin, ImagenOrdenRequest } from '../models/imagen.model';
import { Metricas } from '../models/metricas.model';
import { PageResponse } from '../models/page-response.model';
import { PerfumeAdmin, PerfumeRequest } from '../models/perfume.model';
import { PerfumeAdminService } from './perfume-admin.service';

function perfume(overrides: Partial<PerfumeAdmin> = {}): PerfumeAdmin {
  return {
    id: 42,
    nombre: 'Sauvage',
    marca: 'Dior',
    replica: false,
    descripcion: 'Fresco y amaderado',
    familiaId: 2,
    familiaNombre: 'Amaderada',
    genero: 'HOMBRE',
    presentacionMl: 100,
    concentracion: 'EDT',
    precio: 185000,
    precioOferta: null,
    stock: 3,
    destacado: true,
    nuevo: false,
    piramideOlfativa: null,
    conFoto: true,
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-10T10:00:00Z',
    ...overrides,
  };
}

function emptyPage(): PageResponse<PerfumeAdmin> {
  return {
    content: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
  };
}

function imagenes(): ImagenAdmin[] {
  return [
    { id: 7, url: 'https://res.cloudinary.com/isabel/sauvage-1.jpg', orden: 0, principal: true },
    { id: 8, url: 'https://res.cloudinary.com/isabel/sauvage-2.jpg', orden: 1, principal: false },
  ];
}

describe('PerfumeAdminService', () => {
  let service: PerfumeAdminService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(PerfumeAdminService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('list', () => {
    it('defaults to page 0 and size 10 without sending empty filters', () => {
      service.list().subscribe();

      const request = httpMock.expectOne(
        (req) => req.url === '/api/admin/perfumes',
      );
      expect(request.request.method).toBe('GET');
      expect(request.request.params.get('page')).toBe('0');
      expect(request.request.params.get('size')).toBe('10');
      expect(request.request.params.has('search')).toBe(false);
      expect(request.request.params.has('familiaId')).toBe(false);
      expect(request.request.params.has('genero')).toBe(false);
      expect(request.request.params.has('stock')).toBe(false);
      expect(request.request.params.has('conFoto')).toBe(false);

      request.flush(emptyPage());
    });

    it('trims the search, sends the active filters and keeps conFoto=false', () => {
      service
        .list({
          search: '  Sauvage  ',
          familiaId: 2,
          genero: 'HOMBRE',
          stock: 'DISPONIBLE',
          // false es un filtro válido ("sin foto"): debe viajar igual.
          conFoto: false,
        })
        .subscribe();

      const request = httpMock.expectOne(
        (req) => req.url === '/api/admin/perfumes',
      );
      expect(request.request.params.get('search')).toBe('Sauvage');
      expect(request.request.params.get('familiaId')).toBe('2');
      expect(request.request.params.get('genero')).toBe('HOMBRE');
      expect(request.request.params.get('stock')).toBe('DISPONIBLE');
      expect(request.request.params.get('conFoto')).toBe('false');
      expect(request.request.params.get('page')).toBe('0');
      expect(request.request.params.get('size')).toBe('10');

      request.flush(emptyPage());
    });

    it('omits null filters and blank search', () => {
      service
        .list({
          search: '   ',
          familiaId: null,
          genero: null,
          stock: null,
          conFoto: null,
          page: 2,
          size: 25,
        })
        .subscribe();

      const request = httpMock.expectOne(
        (req) => req.url === '/api/admin/perfumes',
      );
      expect(request.request.params.has('search')).toBe(false);
      expect(request.request.params.has('familiaId')).toBe(false);
      expect(request.request.params.has('genero')).toBe(false);
      expect(request.request.params.has('stock')).toBe(false);
      expect(request.request.params.has('conFoto')).toBe(false);
      expect(request.request.params.get('page')).toBe('2');
      expect(request.request.params.get('size')).toBe('25');

      request.flush(emptyPage());
    });
  });

  describe('reads', () => {
    it('requests the dashboard metrics from /api/admin/metricas', () => {
      const metricas: Metricas = {
        totalPerfumes: 24,
        agotados: 6,
        totalUnidades: 57,
      };
      let response: Metricas | undefined;
      service.metricas().subscribe((result) => {
        response = result;
      });

      const request = httpMock.expectOne('/api/admin/metricas');
      expect(request.request.method).toBe('GET');
      request.flush(metricas);

      expect(response).toEqual(metricas);
    });

    it('requests a single perfume by id', () => {
      service.get(42).subscribe();

      const request = httpMock.expectOne('/api/admin/perfumes/42');
      expect(request.request.method).toBe('GET');
      request.flush(perfume());
    });
  });

  describe('create and update', () => {
    const request: PerfumeRequest = {
      nombre: 'Sauvage',
      marca: 'Dior',
      replica: false,
      descripcion: 'Fresco y amaderado',
      familiaId: 2,
      genero: 'HOMBRE',
      presentacionMl: 100,
      concentracion: 'EDT',
      precio: 185000,
      precioOferta: null,
      stock: 3,
      destacado: true,
      nuevo: false,
      piramideOlfativa: null,
    };

    it('creates a perfume with POST /api/admin/perfumes and the full body', () => {
      service.create(request).subscribe();

      const httpRequest = httpMock.expectOne('/api/admin/perfumes');
      expect(httpRequest.request.method).toBe('POST');
      expect(httpRequest.request.body).toEqual(request);
      httpRequest.flush(perfume());
    });

    it('updates a perfume with PUT /api/admin/perfumes/{id} and the full body', () => {
      service.update(42, request).subscribe();

      const httpRequest = httpMock.expectOne('/api/admin/perfumes/42');
      expect(httpRequest.request.method).toBe('PUT');
      expect(httpRequest.request.body).toEqual(request);
      httpRequest.flush(perfume());
    });
  });

  describe('mutations', () => {
    it('updates the stock with PATCH /api/admin/perfumes/{id}/stock and {stock}', () => {
      let response: PerfumeAdmin | undefined;
      service.updateStock(42, 0).subscribe((result) => {
        response = result;
      });

      const request = httpMock.expectOne('/api/admin/perfumes/42/stock');
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ stock: 0 });

      request.flush(perfume({ stock: 0 }));
      expect(response?.stock).toBe(0);
    });

    it('updates only the changed label with PATCH /api/admin/perfumes/{id}/etiquetas', () => {
      service.updateEtiquetas(42, { destacado: true }).subscribe();

      const request = httpMock.expectOne('/api/admin/perfumes/42/etiquetas');
      expect(request.request.method).toBe('PATCH');
      // Solo viaja el campo que cambió: nuevo no se toca.
      expect(request.request.body).toEqual({ destacado: true });

      request.flush(perfume({ destacado: true }));
    });

    it('can clear the "nuevo" label sending only {nuevo:false}', () => {
      service.updateEtiquetas(42, { nuevo: false }).subscribe();

      const request = httpMock.expectOne('/api/admin/perfumes/42/etiquetas');
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ nuevo: false });

      request.flush(perfume({ nuevo: false }));
    });

    it('uploads images as multipart with every file under the "files" field', () => {
      const files = [
        new File(['jpeg-content'], 'sauvage-1.jpg', { type: 'image/jpeg' }),
        new File(['png-content'], 'sauvage-2.png', { type: 'image/png' }),
      ];
      let response: ImagenAdmin[] | undefined;
      service.uploadImagenes(42, files).subscribe((result) => {
        response = result;
      });

      const request = httpMock.expectOne('/api/admin/perfumes/42/imagenes');
      expect(request.request.method).toBe('POST');
      expect(request.request.body).toBeInstanceOf(FormData);

      const data = request.request.body as FormData;
      const sent = data.getAll('files');
      expect(sent).toHaveLength(2);
      expect(sent.map((file) => (file as File).name)).toEqual([
        'sauvage-1.jpg',
        'sauvage-2.png',
      ]);

      request.flush(imagenes());
      expect(response).toEqual(imagenes());
    });

    it('reorders images with PUT /api/admin/perfumes/{id}/imagenes/orden', () => {
      const order: ImagenOrdenRequest = { imagenIds: [8, 7], principalId: 8 };
      service.reorderImagenes(42, order).subscribe();

      const request = httpMock.expectOne(
        '/api/admin/perfumes/42/imagenes/orden',
      );
      expect(request.request.method).toBe('PUT');
      expect(request.request.body).toEqual(order);

      request.flush(imagenes());
    });

    it('deletes a perfume with DELETE /api/admin/perfumes/{id}', () => {
      let completed = false;
      service.remove(42).subscribe(() => {
        completed = true;
      });

      const request = httpMock.expectOne('/api/admin/perfumes/42');
      expect(request.request.method).toBe('DELETE');
      request.flush(null);

      expect(completed).toBe(true);
    });

    it('deletes an image with DELETE /api/admin/imagenes/{id}', () => {
      service.removeImagen(8).subscribe();

      const request = httpMock.expectOne('/api/admin/imagenes/8');
      expect(request.request.method).toBe('DELETE');
      request.flush(null);
    });
  });
});
