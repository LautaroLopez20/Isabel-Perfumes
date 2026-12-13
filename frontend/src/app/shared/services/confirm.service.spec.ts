import { TestBed } from '@angular/core/testing';
import { ConfirmService } from './confirm.service';

describe('ConfirmService', () => {
  let service: ConfirmService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ConfirmService);
  });

  it('resolves true when the admin accepts the confirmation', async () => {
    const pending = service.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Sauvage 100 ml"?',
      danger: true,
    });

    expect(service.request()).not.toBeNull();

    service.accept();

    await expect(pending).resolves.toBe(true);
    expect(service.request()).toBeNull();
  });

  it('resolves false when the admin cancels the confirmation', async () => {
    const pending = service.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Bleu de Chanel 100 ml"?',
    });

    service.cancel();

    await expect(pending).resolves.toBe(false);
    expect(service.request()).toBeNull();
  });

  it('resolves the previous confirmation as false when a new one is opened', async () => {
    const first = service.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Sauvage 100 ml"?',
    });
    const second = service.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Bleu de Chanel 100 ml"?',
    });

    // La primera queda descartada: no debe quedar una promesa colgada.
    await expect(first).resolves.toBe(false);
    // La segunda sigue pendiente hasta que el admin responda.
    expect(service.request()?.message).toContain('Bleu de Chanel');

    service.accept();

    await expect(second).resolves.toBe(true);
  });
});
