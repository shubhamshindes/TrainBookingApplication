import { Routes } from '@angular/router';
import { authGuard, adminGuard } from './core/auth.guard';

export const appRoutes: Routes = [
  { path: '', loadComponent: () => import('./features/home/home.component').then((module) => module.HomeComponent), title: 'Trackline — train journeys, made simple' },
  { path: 'trains', canActivate: [authGuard], loadComponent: () => import('./features/trains/train-search.component').then((module) => module.TrainSearchComponent), title: 'Find trains — Trackline' },
  { path: 'bookings', canActivate: [authGuard], loadComponent: () => import('./features/bookings/bookings.component').then((module) => module.BookingsComponent), title: 'My bookings — Trackline' },
  { path: 'assistant', canActivate: [authGuard], loadComponent: () => import('./features/assistant/assistant.component').then((module) => module.AssistantComponent), title: 'Travel help — Trackline' },
  { path: 'account', canActivate: [authGuard], loadComponent: () => import('./features/account/account.component').then((module) => module.AccountComponent), title: 'Your account — Trackline' },
  { path: 'admin/login', data: { adminPortal: true }, loadComponent: () => import('./features/auth/login.component').then((module) => module.LoginComponent), title: 'Administrator sign in — Trackline' },
  { path: 'admin/setup', loadComponent: () => import('./features/auth/admin-setup.component').then((module) => module.AdminSetupComponent), title: 'Initial administrator setup — Trackline' },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./features/admin/admin.component').then((module) => module.AdminComponent),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'trains' },
      { path: 'trains', loadComponent: () => import('./features/admin/train-management.component').then((module) => module.TrainManagementComponent), title: 'Manage trains — Trackline' },
      { path: 'users', loadComponent: () => import('./features/admin/user-management.component').then((module) => module.UserManagementComponent), title: 'Manage passengers — Trackline' }
    ],
    title: 'Network management — Trackline'
  },
  { path: 'login', loadComponent: () => import('./features/auth/login.component').then((module) => module.LoginComponent), title: 'Sign in — Trackline' },
  { path: 'signup', loadComponent: () => import('./features/auth/signup.component').then((module) => module.SignupComponent), title: 'Create account — Trackline' },
  { path: 'forgot-password', loadComponent: () => import('./features/auth/forgot-password.component').then((module) => module.ForgotPasswordComponent), title: 'Reset password — Trackline' },
  { path: '**', redirectTo: '' }
];
