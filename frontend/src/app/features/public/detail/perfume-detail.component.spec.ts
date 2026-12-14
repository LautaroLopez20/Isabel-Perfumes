import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  PublicConfig,
  PublicPerfume,
} from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { PerfumeDetailComponent } from './perfume-detail.component';

const CONFIG: PublicConfig = {
  whatsapp: '54 9 11 4444-5555',
  instagram: 'isabel.perfumes',
  direccion: 'Av. Rivadavia 1234, CABA',
  horarios: 'Lunes a sábados de 10 a 19',
  textoRetiro: 'Retiro en el local',
  heroTitulo: 'Perfumes originales',
  heroSubtitulo: 'Elegí tu fragancia',
  sobreTexto: 'Sobre Isabel Perfumes',
};

function perfume(overrides: Partial<PublicPerfume> = {}): PublicPerfume {
  return {
    id: 42,
    nombre: 'Sauvage',
    marca: 'Dior',
    replica: false,
    descripcion: 'Fresco y amaderado',
    familia: { id: 2, nombre: 'Amaderada' },
    genero: 'HOMBRE',
    presentacionMl: 100,
    concentracion: 'EDT',
    precio: 185000,
    precioOferta: null,
    disponible: true,
    destacado: false,
    nuevo: false,
    piramideOlfativa: 'Bergamota, pimienta y ambroxan',
    imagenes: [],
    createdAt: '2026-12-01T10:00:00Z',
    ...overrides,
  };
}

function render(
  data: PublicPerfume,
  config: PublicConfig = CONFIG,
): ComponentFixture<PerfumeDetailComponent> {
  const catalog = {
    get: vi.fn(() => of(data)),
    config: vi.fn(() => of(config)),
  };

  TestBed.configureTestingModule({
    imports: [PerfumeDetailComponent],
    providers: [
      provideRouter([]),
      {
        provide: ActivatedRoute,
        useValue: {
          paramMap: of(convertToParamMap({ id: String(data.id) })),
        },
      },
      { provide: PublicCatalogService, useValue: catalog },
    ],
  });

  const fixture = TestBed.createComponent(PerfumeDetailComponent);
  fixture.detectChanges();
  return fixture;
}

function badgeLabels(fixture: ComponentFixture<PerfumeDetailComponent>): string[] {
  return Array.from(
    (fixture.nativeElement as HTMLElement).querySelectorAll('.pub-badge'),
  ).map((badge) => badge.textContent?.trim() ?? '');
}

describe('PerfumeDetailComponent', () => {
  it('sold out hides every contact button', () => {
    const fixture = render(perfume({ disponible: false }));
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).toContain('Agotado');
    // Invariante de dominio: stock 0 ⇒ sin botón de contacto.
    expect(element.querySelector('a[href*="wa.me"]')).toBeNull();
    expect(element.querySelector('a[href*="instagram.com"]')).toBeNull();
    expect(element.textContent).not.toContain('WhatsApp');
    expect(element.textContent).not.toContain('Instagram');
  });

  it('shows the offer price and prefills WhatsApp with the current price', () => {
    const fixture = render(perfume({ precio: 185000, precioOferta: 155000 }));
    const element = fixture.nativeElement as HTMLElement;

    // El precio regular se tacha y la oferta es el precio vigente.
    expect(element.querySelector('s')?.textContent).toContain('$185.000');
    expect(element.textContent).toContain('$155.000');

    const whatsapp = element.querySelector<HTMLAnchorElement>(
      'a[href*="wa.me"]',
    );
    expect(whatsapp).not.toBeNull();

    const message = new URL(whatsapp!.href).searchParams.get('text') ?? '';
    expect(message).toContain('"Sauvage"');
    expect(message).toContain('Dior');
    expect(message).toContain('100 ml');
    expect(message).toContain('$155.000');
    expect(message).not.toContain('$185.000');
  });

  it('priority badge is Oferta over Nuevo over Destacado and Replica is visible', () => {
    const fixture = render(
      perfume({
        replica: true,
        precioOferta: 150000,
        nuevo: true,
        destacado: true,
      }),
    );

    // Con las tres etiquetas, gana Oferta y "Réplica" sigue visible.
    expect(badgeLabels(fixture)).toContain('Réplica');
    expect(badgeLabels(fixture)).toContain('Oferta');
    expect(badgeLabels(fixture)).not.toContain('Nuevo');
    expect(badgeLabels(fixture)).not.toContain('Destacado');

    // Sin oferta, Nuevo gana sobre Destacado.
    fixture.componentInstance.perfume.set(
      perfume({
        replica: true,
        precioOferta: null,
        nuevo: true,
        destacado: true,
      }),
    );
    fixture.detectChanges();
    expect(badgeLabels(fixture)).toContain('Nuevo');
    expect(badgeLabels(fixture)).not.toContain('Destacado');

    // Sin oferta ni nuevo, queda Destacado.
    fixture.componentInstance.perfume.set(
      perfume({
        replica: false,
        precioOferta: null,
        nuevo: false,
        destacado: true,
      }),
    );
    fixture.detectChanges();
    expect(badgeLabels(fixture)).toContain('Destacado');
    expect(badgeLabels(fixture)).not.toContain('Réplica');
  });
});
