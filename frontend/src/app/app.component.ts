import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  templateUrl: './app.component.html',
  imports: [RouterOutlet],
  // Shell sin estado propio: OnPush es seguro y evita CD innecesaria.
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AppComponent {}
