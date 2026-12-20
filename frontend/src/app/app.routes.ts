import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'events' },
  {
    path: 'login',
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/register.component').then((m) => m.RegisterComponent),
  },
  {
    path: 'events',
    loadComponent: () =>
      import('./features/events/event-catalog.component').then((m) => m.EventCatalogComponent),
  },
  {
    path: 'events/:id',
    loadComponent: () =>
      import('./features/events/event-detail.component').then((m) => m.EventDetailComponent),
  },
  {
    path: 'my-tickets',
    canActivate: [roleGuard(['PARTICIPANT'])],
    loadComponent: () =>
      import('./features/tickets/my-tickets.component').then((m) => m.MyTicketsComponent),
  },
  {
    path: 'organizer',
    canActivate: [roleGuard(['ORGANIZER'])],
    loadComponent: () =>
      import('./features/organizer/organizer-events.component').then(
        (m) => m.OrganizerEventsComponent
      ),
  },
  {
    path: 'organizer/events/new',
    canActivate: [roleGuard(['ORGANIZER'])],
    loadComponent: () =>
      import('./features/organizer/event-form.component').then((m) => m.EventFormComponent),
  },
  {
    path: 'organizer/events/:id/edit',
    canActivate: [roleGuard(['ORGANIZER'])],
    loadComponent: () =>
      import('./features/organizer/event-form.component').then((m) => m.EventFormComponent),
  },
  {
    path: 'organizer/events/:id/dashboard',
    canActivate: [roleGuard(['ORGANIZER'])],
    loadComponent: () =>
      import('./features/organizer/event-dashboard.component').then(
        (m) => m.EventDashboardComponent
      ),
  },
  {
    path: 'staff/checkin',
    canActivate: [roleGuard(['STAFF', 'ORGANIZER'])],
    loadComponent: () =>
      import('./features/staff/checkin-scanner.component').then((m) => m.CheckInScannerComponent),
  },
  { path: '**', redirectTo: 'events' },
];