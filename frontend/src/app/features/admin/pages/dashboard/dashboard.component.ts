import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Metricas } from '../../../../core/models/metricas.model';
import { PerfumeAdminService } from '../../../../core/services/perfume-admin.service';
import { extractApiError } from '../../../../core/utils/http-error.util';

/** Dashboard con las tres métricas del panel (SPEC 6.13). */
@Component({
  selector: 'app-admin-dashboard',
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss',
  imports: [RouterLink],
})
export class DashboardComponent implements OnInit {
  private readonly perfumes = inject(PerfumeAdminService);

  readonly metricas = signal<Metricas | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.perfumes.metricas().subscribe({
      next: (metricas) => {
        this.metricas.set(metricas);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.error.set(extractApiError(err));
        this.loading.set(false);
      },
    });
  }
}
