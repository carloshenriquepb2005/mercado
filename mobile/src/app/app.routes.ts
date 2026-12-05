import type { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { changeLogsGuard } from './core/config/change-logs.guard';
import { configurationGuard } from './core/config/configuration.guard';
import { serverConfigurationGuard } from './core/config/server-configuration.guard';
import { userManagementGuard } from './core/config/user-management.guard';
import { licenseGuard } from './core/license/license.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  {
    path: 'configuracao-servidor',
    canActivate: [serverConfigurationGuard],
    loadComponent: () =>
      import('./features/menu/pages/server-configuration/server-configuration.page')
        .then((m) => m.ServerConfigurationPage)
  },
  {
    path: 'licenca',
    canActivate: [configurationGuard],
    loadComponent: () => import('./features/license/pages/license/license.page').then((m) => m.LicensePage)
  },
  {
    path: 'login',
    canActivate: [configurationGuard, licenseGuard],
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
    path: 'menu',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/menu/pages/menu/menu.page').then((m) => m.MenuPage)
  },
  {
    path: 'menu/historico',
    canActivate: [configurationGuard, authGuard],
    loadComponent: () =>
      import('./features/change-logs/pages/my-history/my-history.page').then((m) => m.MyHistoryPage)
  },
  {
    path: 'menu/logs',
    canActivate: [configurationGuard, authGuard, changeLogsGuard],
    loadComponent: () =>
      import('./features/change-logs/pages/change-logs/change-logs.page').then((m) => m.ChangeLogsPage)
  },
  {
    path: 'usuarios',
    canActivate: [configurationGuard, authGuard, userManagementGuard],
    loadComponent: () =>
      import('./features/user-management/pages/user-management/user-management.page')
        .then((m) => m.UserManagementPage)
  },
  { path: '**', redirectTo: 'login' }
];
