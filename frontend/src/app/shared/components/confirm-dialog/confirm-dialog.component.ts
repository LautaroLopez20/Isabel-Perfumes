import {
  Component,
  ElementRef,
  ViewChild,
  effect,
  inject,
} from '@angular/core';
import { ConfirmService } from '../../services/confirm.service';

/** Modal de confirmación genérico (borrados, acciones destructivas). */
@Component({
  selector: 'app-confirm-dialog',
  templateUrl: './confirm-dialog.component.html',
  styleUrl: './confirm-dialog.component.scss',
})
export class ConfirmDialogComponent {
  readonly confirm = inject(ConfirmService);

  @ViewChild('dialogCard') private dialogCard?: ElementRef<HTMLDivElement>;

  constructor() {
    // Al abrirse, enfocar la tarjeta para que Tab/Enter partan de ahí.
    effect(() => {
      if (this.confirm.request()) {
        setTimeout(() => this.dialogCard?.nativeElement.focus(), 0);
      }
    });
  }

  onOverlayClick(): void {
    this.confirm.cancel();
  }

  onKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape') {
      this.confirm.cancel();
    }
  }
}
