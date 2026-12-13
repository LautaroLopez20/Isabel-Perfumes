import { Routes } from '@angular/router';
import { authGuard } from '../../core/guards/auth.guard';
import { AdminLayoutComponent } from './layout/admin-layout.component';
import { ConfiguracionComponent } from './pages/configuracion/configuracion.component';
import { CuentaComponent } from './pages/cuenta/cuenta.component';
import { DashboardComponent } from './pages/dashboard/dashboard.component';
import { FamiliasComponent } from './pages/familias/familias.component';
import { ImportExportComponent } from './pages/import-export/import-export.component';
import { LoginComponent } from './pages/login/login.component';
import { PerfumeFormComponent } from './pages/perfumes/perfume-form.component';
import { PerfumePhotosComponent } from './pages/perfumes/perfume-photos.component';
import { PerfumesTableComponent } from './pages/perfumes/perfumes-table.component';

/**
 * Rutas del panel, cargadas en lazy desde app.routes.ts (/admin).
 * - /admin/login: pública.
 * - /admin/**: protegida por authGuard, dentro del layout del panel.
 */
export const adminRoutes: Routes = [
  { path: 'login', component: LoginComponent },
  {
    path: '',
    component: AdminLayoutComponent,
    canActivate: [authGuard],
    children: [
      { path: 'dashboard', component: DashboardComponent },
      { path: 'perfumes', component: PerfumesTableComponent },
      { path: 'perfumes/nuevo', component: PerfumeFormComponent },
      { path: 'perfumes/:id/editar', component: PerfumeFormComponent },
      { path: 'perfumes/:id/fotos', component: PerfumePhotosComponent },
      { path: 'familias', component: FamiliasComponent },
      { path: 'configuracion', component: ConfiguracionComponent },
      { path: 'import-export', component: ImportExportComponent },
      { path: 'cuenta', component: CuentaComponent },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
  { path: '**', redirectTo: '' },
];
