import { Injectable, signal } from '@angular/core';

export type ToastSeverity = 'success' | 'error' | 'info';

export interface ToastMessage {
  id: number;
  severity: ToastSeverity;
  text: string;
}

/**
 * Toasts del admin (equivalente liviano a p-toast, sin dependencias extra).
 * Se renderizan con <app-toast /> en el layout.
 */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly messages = signal<ToastMessage[]>([]);
  private counter = 0;

  readonly items = this.messages.asReadonly();

  success(text: string): void {
    this.push('success', text);
  }

  error(text: string): void {
    this.push('error', text);
  }

  info(text: string): void {
    this.push('info', text);
  }

  dismiss(id: number): void {
    this.messages.update((list) => list.filter((m) => m.id !== id));
  }

  private push(severity: ToastSeverity, text: string): void {
    const id = ++this.counter;
    this.messages.update((list) => [...list, { id, severity, text }]);
    setTimeout(() => this.dismiss(id), 4000);
  }
}
