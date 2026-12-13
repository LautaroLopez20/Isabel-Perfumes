import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { PageResponse } from '../models/page-response.model';
import {
  PublicConfig,
  PublicPerfume,
} from '../models/public-catalog.model';
import { PublicCatalogService } from './public-catalog.service';

const CONFIG: PublicConfig = {
  whatsapp: '54 9 11 5555-5555',
  instagram: 'isabel.perfumes',
  direccion: 'Av. Rivadavia 1234, CABA',
  horarios: 'Lunes a sábados de 10 a 19',
  textoRetiro: 'Retiro en el local',
  heroTitulo: 'Perfumes originales',
  heroSubtitulo: 'Elegí tu fragancia',
  sobreTexto: 'Sobre Isabel Perfumes',
};

function emptyPage(): PageResponse<PublicPerfume> {
  return {
    content: [],
    page: 0,
    size: 24,
    totalElements: 0,
    totalPages: 0,
  };
}

describe('PublicCatalogService', () => {
  let service: PublicCatalogService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(PublicCatalogService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('requests the public config once and serves the cached value to later subscribers', () => {
    let first: PublicConfig | undefined;
    let second: PublicConfig | undefined;

    service.config().subscribe((config) => {
      first = config;
    });
    service.config().subscribe((config) => {
      second = config;
    });

    // expectOne falla si la segunda suscripción dispara otra request.
    const request = httpMock.expectOne('/api/public/config');
    expect(request.request.method).toBe('GET');
    request.flush(CONFIG);

    expect(first).toEqual(CONFIG);
    expect(second).toEqual(CONFIG);
  });

  it('re-requests the public config after a failure instead of caching the error', () => {
    let firstError: unknown;
    service.config().subscribe({
      error: (error: unknown) => {
        firstError = error;
      },
    });

    httpMock
      .expectOne('/api/public/config')
      .flush(null, { status: 500, statusText: 'Server Error' });

    expect(firstError).toBeTruthy();

    // El fallo no debe quedar cacheado: el siguiente intento vuelve a pedir.
    let retried: PublicConfig | undefined;
    service.config().subscribe((config) => {
      retried = config;
    });

    const retry = httpMock.expectOne('/api/public/config');
    retry.flush(CONFIG);

    expect(retried).toEqual(CONFIG);
  });

  it('sends only the active filters, leaving disponible out when it is false', () => {
    service
      .list(
        {
          search: '  Sauvage  ',
          familiaId: null,
          genero: 'HOMBRE',
          marca: '  Dior ',
          disponible: false,
          oferta: false,
          replica: false,
        },
        0,
        24,
      )
      .subscribe();

    const request = httpMock.expectOne(
      (req) => req.url === '/api/public/perfumes',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('search')).toBe('Sauvage');
    expect(request.request.params.get('genero')).toBe('HOMBRE');
    expect(request.request.params.get('marca')).toBe('Dior');
    // SPEC: el filtro "disponible" está desactivado por defecto; false no viaja.
    expect(request.request.params.has('disponible')).toBe(false);
    expect(request.request.params.has('oferta')).toBe(false);
    expect(request.request.params.has('replica')).toBe(false);
    expect(request.request.params.has('familiaId')).toBe(false);
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('24');

    request.flush(emptyPage());
  });

  it('sends disponible=true when the available-only filter is on', () => {
    service.list({ disponible: true }).subscribe();

    const request = httpMock.expectOne(
      (req) => req.url === '/api/public/perfumes',
    );
    expect(request.request.params.get('disponible')).toBe('true');
    // Sin página explícita usa la primera tanda de 24 del catálogo.
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('24');

    request.flush(emptyPage());
  });

  it('asks for the home featured perfumes with limit 8', () => {
    service.destacados().subscribe();

    const request = httpMock.expectOne(
      (req) => req.url === '/api/public/perfumes/destacados',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('limit')).toBe('8');

    request.flush([]);
  });

  it('requests the detail of a single presentation by id', () => {
    service.get(7).subscribe();

    const request = httpMock.expectOne('/api/public/perfumes/7');
    expect(request.request.method).toBe('GET');

    request.flush(null);
  });
});
