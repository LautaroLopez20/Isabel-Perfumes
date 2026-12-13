import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Configuracion } from '../models/configuracion.model';
import { ConfiguracionAdminService } from './configuracion-admin.service';

const CONFIGURACION: Configuracion = {
  whatsapp: '54 9 11 5555-5555',
  instagram: 'isabel.perfumes',
  direccion: 'Av. Rivadavia 1234, CABA',
  horarios: 'Lunes a sábados de 10 a 19',
  textoRetiro: 'Retiro en el local',
  heroTitulo: 'Perfumes originales',
  heroSubtitulo: 'Elegí tu fragancia',
  sobreTexto: 'Sobre Isabel Perfumes',
};

describe('ConfiguracionAdminService', () => {
  let service: ConfiguracionAdminService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ConfiguracionAdminService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('loads the configuration with GET /api/admin/configuracion', () => {
    let response: Configuracion | undefined;
    service.get().subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/admin/configuracion');
    expect(request.request.method).toBe('GET');
    request.flush(CONFIGURACION);

    expect(response).toEqual(CONFIGURACION);
  });

  it('saves the configuration with PUT /api/admin/configuracion and the exact object', () => {
    const update = {
      whatsapp: '54 9 11 4444-4444',
      // "" limpia el valor en el backend; el servicio no debe filtrarlo.
      instagram: '',
    };
    let response: Configuracion | undefined;
    service.update(update).subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/admin/configuracion');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      whatsapp: '54 9 11 4444-4444',
      instagram: '',
    });

    request.flush({ ...CONFIGURACION, ...update });
    expect(response?.whatsapp).toBe('54 9 11 4444-4444');
    expect(response?.instagram).toBe('');
  });
});
