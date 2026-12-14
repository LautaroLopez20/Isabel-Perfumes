import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { Observable, Subject, of } from 'rxjs';
import {
  PublicConfig,
  PublicPerfume,
} from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { HomeComponent } from './home.component';

function config(overrides: Partial<PublicConfig> = {}): PublicConfig {
  return {
    whatsapp: '54 9 11 4444-5555',
    instagram: 'isabel.perfumes',
    direccion: 'Av. Rivadavia 1234, CABA',
    horarios: 'Lunes a sábados de 10 a 19',
    textoRetiro: 'Retiro en el local',
    heroTitulo: 'Perfumes originales',
    heroSubtitulo: 'Elegí tu fragancia',
    sobreTexto: 'Perfumería con retiro en persona en CABA.',
    ...overrides,
  };
}

function perfume(overrides: Partial<PublicPerfume> = {}): PublicPerfume {
  return {
    id: 7,
    nombre: 'Good Girl',
    marca: 'Carolina Herrera',
    replica: false,
    descripcion: 'Oriental floral',
    familia: { id: 4, nombre: 'Oriental/Ambarada' },
    genero: 'MUJER',
    presentacionMl: 80,
    concentracion: 'EDP',
    precio: 165000,
    precioOferta: null,
    disponible: true,
    destacado: true,
    nuevo: false,
    piramideOlfativa: 'Almizcle, vainilla y flor de tomate',
    imagenes: [],
    createdAt: '2026-12-01T10:00:00Z',
    ...overrides,
  };
}

interface RenderOptions {
  destacados?: Observable<PublicPerfume[] | null>;
  config?: Observable<PublicConfig>;
}

function render(options: RenderOptions = {}): ComponentFixture<HomeComponent> {
  const catalog = {
    destacados: vi.fn(() => options.destacados ?? of([] as PublicPerfume[])),
    config: vi.fn(() => options.config ?? of(config())),
  };

  TestBed.configureTestingModule({
    imports: [HomeComponent],
    providers: [
      provideRouter([]),
      { provide: PublicCatalogService, useValue: catalog },
    ],
  });

  const fixture = TestBed.createComponent(HomeComponent);
  fixture.detectChanges();
  return fixture;
}

describe('HomeComponent', () => {
  it('distinguishes an empty catalog from a network error', () => {
    // El mismo componente, dos respuestas distintas del endpoint de destacados.
    const destacados$ = new Subject<PublicPerfume[] | null>();
    const fixture = render({ destacados: destacados$.asObservable() });
    const element = fixture.nativeElement as HTMLElement;

    // Catálogo vacío: mensaje de estado vacío, sin error ni reintento.
    destacados$.next([]);
    fixture.detectChanges();
    expect(element.textContent).toContain('Todavía no hay destacados.');
    expect(element.textContent).not.toContain('Error al cargar los destacados');
    expect(
      Array.from(element.querySelectorAll('button')).some(
        (button) => button.textContent?.trim() === 'Reintentar',
      ),
    ).toBe(false);

    // Error de red: mensaje de error con botón Reintentar, sin estado vacío.
    destacados$.error(new HttpErrorResponse({ status: 0, statusText: 'offline' }));
    fixture.detectChanges();
    expect(element.textContent).toContain('Error al cargar los destacados');
    expect(element.textContent).not.toContain('Todavía no hay destacados.');

    const retry = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Reintentar',
    );
    expect(retry).toBeDefined();

    // Reintentar vuelve a pedir los destacados al servicio.
    const catalog = TestBed.inject(PublicCatalogService) as unknown as {
      destacados: ReturnType<typeof vi.fn>;
    };
    const callsBefore = catalog.destacados.mock.calls.length;
    retry!.click();
    expect(catalog.destacados.mock.calls.length).toBe(callsBefore + 1);
  });

  it('hides optional blocks when config is empty', () => {
    const fixture = render({
      destacados: of([perfume()]),
      config: of(
        config({
          sobreTexto: '',
          whatsapp: '',
          instagram: '',
          heroTitulo: '',
          heroSubtitulo: '',
        }),
      ),
    });
    const element = fixture.nativeElement as HTMLElement;

    // Bloques opcionales ocultos: sin "Sobre…" y sin CTA de contacto.
    expect(element.querySelector('.home-about')).toBeNull();
    expect(element.querySelector('.home-cta')).toBeNull();
    expect(element.textContent).not.toContain('Sobre Isabel Perfumes');
    expect(element.textContent).not.toContain('¿Buscás un perfume?');
    expect(element.querySelector('a[href*="wa.me"]')).toBeNull();
    expect(element.querySelector('a[href*="instagram.com"]')).toBeNull();

    // El hero (no opcional) usa el fallback editorial.
    expect(element.textContent).toContain('Perfumes que dejan huella');

    // Contraste: con config cargada, los bloques aparecen.
    TestBed.resetTestingModule();
    const withConfig = render({
      destacados: of([perfume()]),
      config: of(config()),
    });
    const configured = withConfig.nativeElement as HTMLElement;
    expect(configured.querySelector('.home-about')).not.toBeNull();
    expect(configured.querySelector('.home-cta')).not.toBeNull();
    expect(configured.textContent).toContain('Sobre Isabel Perfumes');
    expect(configured.querySelector('a[href*="wa.me"]')).not.toBeNull();
  });
});
