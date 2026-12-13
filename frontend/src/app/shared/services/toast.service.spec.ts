import { TestBed } from '@angular/core/testing';
import { ToastService } from './toast.service';

describe('ToastService', () => {
  let service: ToastService;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({});
    service = TestBed.inject(ToastService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('adds success, error and info messages with their severity and an incremental id', () => {
    service.success('Perfume guardado');
    service.error('No se pudo guardar el perfume');
    service.info('Importación lista para confirmar');

    const items = service.items();

    expect(items.map((item) => item.severity)).toEqual([
      'success',
      'error',
      'info',
    ]);
    expect(items.map((item) => item.text)).toEqual([
      'Perfume guardado',
      'No se pudo guardar el perfume',
      'Importación lista para confirmar',
    ]);
    expect(items[1].id).toBe(items[0].id + 1);
    expect(items[2].id).toBe(items[1].id + 1);
  });

  it('auto-dismisses a message after 4 seconds', () => {
    service.success('Perfume guardado');

    expect(service.items()).toHaveLength(1);

    vi.advanceTimersByTime(3999);
    expect(service.items()).toHaveLength(1);

    vi.advanceTimersByTime(1);
    expect(service.items()).toHaveLength(0);
  });

  it('dismisses a single message immediately without waiting for the timer', () => {
    service.success('Perfume guardado');
    service.error('No se pudo guardar el perfume');

    const [saved, failed] = service.items();
    service.dismiss(saved.id);

    expect(service.items()).toEqual([failed]);

    // El timer del mensaje descartado no debe afectar al que sigue visible.
    vi.advanceTimersByTime(4000);
    expect(service.items()).toHaveLength(0);
  });
});
