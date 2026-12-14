import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ConfirmService } from '../../services/confirm.service';
import { ConfirmDialogComponent } from './confirm-dialog.component';

describe('ConfirmDialogComponent', () => {
  let confirm: ConfirmService;
  let fixture: ComponentFixture<ConfirmDialogComponent>;

  function dialog(): HTMLElement | null {
    return fixture.nativeElement.querySelector('[role="alertdialog"]');
  }

  function button(label: string): HTMLButtonElement {
    const found = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
    ).find((element) => element.textContent?.trim() === label);
    if (!found) {
      throw new Error(`Button "${label}" not found`);
    }
    return found as HTMLButtonElement;
  }

  beforeEach(() => {
    // El componente agenda un setTimeout para enfocar la tarjeta; con timers
    // falsos el callback no se ejecuta después de destruir el fixture.
    vi.useFakeTimers();
    TestBed.configureTestingModule({ imports: [ConfirmDialogComponent] });
    confirm = TestBed.inject(ConfirmService);
    fixture = TestBed.createComponent(ConfirmDialogComponent);
  });

  afterEach(() => {
    fixture.destroy();
    vi.useRealTimers();
  });

  it('renders the dialog when a request is set', async () => {
    const pending = confirm.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Sauvage 100 ml"?',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
      danger: true,
    });

    // Regresión NG0203: crear el componente y abrir el modal no debe fallar.
    fixture.detectChanges();

    const element = dialog();
    expect(element).not.toBeNull();
    expect(element!.textContent).toContain('Eliminar perfume');
    expect(element!.textContent).toContain('¿Querés eliminar "Sauvage 100 ml"?');

    confirm.cancel();
    await expect(pending).resolves.toBe(false);
  });

  it('accept resolves true and closes', async () => {
    const pending = confirm.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Bleu de Chanel 100 ml"?',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
      danger: true,
    });
    fixture.detectChanges();

    button('Eliminar').click();

    await expect(pending).resolves.toBe(true);
    expect(confirm.request()).toBeNull();
    fixture.detectChanges();
    expect(dialog()).toBeNull();
  });

  it('cancel resolves false', async () => {
    const pending = confirm.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "La Vie Est Belle 50 ml"?',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
    });
    fixture.detectChanges();

    button('Cancelar').click();

    await expect(pending).resolves.toBe(false);
    expect(confirm.request()).toBeNull();
    fixture.detectChanges();
    expect(dialog()).toBeNull();
  });

  it('overlay click cancels', async () => {
    const pending = confirm.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Good Girl 80 ml"?',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
    });
    fixture.detectChanges();

    const overlay = fixture.nativeElement.querySelector(
      '.confirm-overlay',
    ) as HTMLElement;
    overlay.click();

    await expect(pending).resolves.toBe(false);
    expect(confirm.request()).toBeNull();
  });

  it('escape cancels', async () => {
    const pending = confirm.confirm({
      header: 'Eliminar perfume',
      message: '¿Querés eliminar "Sauvage Elixir 60 ml"?',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
    });
    fixture.detectChanges();

    const overlay = fixture.nativeElement.querySelector(
      '.confirm-overlay',
    ) as HTMLElement;
    overlay.dispatchEvent(
      new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }),
    );

    await expect(pending).resolves.toBe(false);
    expect(confirm.request()).toBeNull();
  });
});
