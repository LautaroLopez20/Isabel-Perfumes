import { Routes } from '@angular/router';
import { CatalogComponent } from './features/public/catalog/catalog.component';
import { HomeComponent } from './features/public/home/home.component';
import { PublicLayoutComponent } from './features/public/layout/public-layout.component';
import { PerfumeDetailComponent } from './features/public/detail/perfume-detail.component';

export const appRoutes: Routes = [
  // Sitio público con layout compartido (header + footer).
  {
    path: '',
    component: PublicLayoutComponent,
    children: [
      { path: '', component: HomeComponent, title: 'Isabel Perfumes' },
      { path: 'catalogo', component: CatalogComponent, title: 'Catálogo · Isabel Perfumes' },
      { path: 'perfume/:id', component: PerfumeDetailComponent, title: 'Ficha · Isabel Perfumes' },
    ],
  },
  {
    path: 'admin',
    loadChildren: () =>
      import('./features/admin/admin.routes').then((m) => m.adminRoutes),
  },
  { path: '**', redirectTo: '' },
];
