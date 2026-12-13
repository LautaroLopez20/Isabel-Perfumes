import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Familia } from '../models/familia.model';
import { FamiliaAdminService } from './familia-admin.service';

describe('FamiliaAdminService', () => {
  let service: FamiliaAdminService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(FamiliaAdminService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('lists the olfactory families with GET /api/admin/familias', () => {
    const familias: Familia[] = [
      { id: 1, nombre: 'Amaderada' },
      { id: 2, nombre: 'Floral' },
    ];
    let response: Familia[] | undefined;
    service.list().subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/admin/familias');
    expect(request.request.method).toBe('GET');
    request.flush(familias);

    expect(response).toEqual(familias);
  });

  it('creates a family with POST /api/admin/familias and body {nombre}', () => {
    let response: Familia | undefined;
    service.create({ nombre: 'Oriental' }).subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/admin/familias');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ nombre: 'Oriental' });
    request.flush({ id: 3, nombre: 'Oriental' });

    expect(response).toEqual({ id: 3, nombre: 'Oriental' });
  });

  it('updates a family with PUT /api/admin/familias/{id} and body {nombre}', () => {
    service.update(3, { nombre: 'Oriental amaderada' }).subscribe();

    const request = httpMock.expectOne('/api/admin/familias/3');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ nombre: 'Oriental amaderada' });
    request.flush({ id: 3, nombre: 'Oriental amaderada' });
  });

  it('deletes a family with DELETE /api/admin/familias/{id}', () => {
    let completed = false;
    service.remove(3).subscribe(() => {
      completed = true;
    });

    const request = httpMock.expectOne('/api/admin/familias/3');
    expect(request.request.method).toBe('DELETE');
    request.flush(null);

    expect(completed).toBe(true);
  });
});
