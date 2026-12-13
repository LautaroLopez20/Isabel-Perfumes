import { Injectable, signal } from '@angular/core';

export interface ConfirmOptions {
  header: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  danger?: boolean;
}

/**
 * Confirmación modal (equivalente liviano a p-confirmDialog).
 * Uso: `if (await this.confirm.confirm({ header, message })) { ... }`
 * Se renderiza con <app-confirm-dialog /> en el layout.
 */
@Injectable({ providedIn: 'root' })
export class ConfirmService {
  readonly request = signal<ConfirmOptions | null>(null);
  private resolve: ((value: boolean) => void) | null = null;

  confirm(options: ConfirmOptions): Promise<boolean> {
    // Si ya había una confirmación abierta, se descarta en false.
    this.resolve?.(false);
    this.request.set(options);
    return new Promise<boolean>((resolve) => {
      this.resolve = resolve;
    });
  }

  accept(): void {
    this.finish(true);
  }

  cancel(): void {
    this.finish(false);
  }

  private finish(value: boolean): void {
    this.request.set(null);
    const pending = this.resolve;
    this.resolve = null;
    pending?.(value);
  }
}
