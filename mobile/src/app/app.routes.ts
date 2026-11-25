import type { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { configurationGuard } from './core/config/configuration.guard';
import { serverConfigurationGuard } from './core/config/server-configuration.guard';
import { userRegistrationGuard } from './core/config/user-registration.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  {
    path: 'configuracao-servidor',
    canActivate: [serverConfigurationGuard],
    loadComponent: () =>
      import('./features/settings/pages/server-configuration/server-configuration.page')
        .then((m) => m.ServerConfigurationPage)
  },
  {
    path: 'login',
    canActivate: [configurationGuard],
    loadComponent: () => import('./features/auth/pages/login/login.page').then((m) => m.LoginPage)
  },
  {
    path: 'home',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () => import('./features/home/pages/home/home.page').then((m) => m.HomePage)
  },
  {
    path: 'scanner',
    pathMatch: 'full',
    redirectTo: 'scanner/consulta'
  },
  {
    path: 'scanner/:modo',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () => import('./features/scanner/pages/scanner/scanner.page').then((m) => m.ScannerPage)
  },
  {
    path: 'consulta-estoque/:codigo',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/product-pricing/pages/product-stock/product-stock.page').then((m) => m.ProductStockPage)
  },
  {
    path: 'produto/:codigo',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/product-pricing/pages/product-price/product-price.page').then((m) => m.ProductPricePage)
  },
  {
    path: 'sucesso',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/product-pricing/pages/pricing-success/pricing-success.page').then((m) => m.PricingSuccessPage)
  },
  {
    path: 'entrada-estoque/:codigo',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/stock-entry/pages/stock-entry/stock-entry.page').then((m) => m.StockEntryPage)
  },
  {
    path: 'entrada-estoque-sucesso',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/stock-entry/pages/stock-entry-success/stock-entry-success.page')
        .then((m) => m.StockEntrySuccessPage)
  },
  {
    path: 'ajustes',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/settings/pages/settings/settings.page').then((m) => m.SettingsPage)
  },
  {
    path: 'cadastro-usuario',
    canActivate: [configurationGuard, authGuard, userRegistrationGuard],
    loadComponent: () =>
      import('./features/user-registration/pages/user-registration/user-registration.page')
        .then((m) => m.UserRegistrationPage)
  },
  { path: '**', redirectTo: 'login' }
];
