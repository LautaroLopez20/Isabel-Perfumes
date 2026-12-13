import { Component, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';

/** Pila de toasts fija (arriba a la derecha en desktop, ancho en mobile). */
@Component({
  selector: 'app-toast',
  templateUrl: './toast.component.html',
  styleUrl: './toast.component.scss',
})
export class ToastComponent {
  readonly toast = inject(ToastService);
}
