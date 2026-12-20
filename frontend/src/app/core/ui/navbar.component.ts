import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import {
  Calendar,
  LayoutDashboard,
  LogIn,
  LogOut,
  LucideAngularModule,
  Menu,
  QrCode,
  Ticket,
  UserPlus,
  X,
} from 'lucide-angular';
import { AuthService } from '../auth/auth.service';
import { Role } from '../models/api.models';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, LucideAngularModule],
  template: `
    <header class="sticky top-0 z-40 bg-white/90 backdrop-blur border-b border-slate-200">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div class="flex h-16 items-center justify-between gap-4">
          <a routerLink="/events" class="flex items-center gap-2.5 group">
            <div class="h-9 w-9 rounded-xl bg-indigo-600 text-white flex items-center justify-center shadow-sm group-hover:bg-indigo-700 transition">
              <lucide-icon [img]="QrCodeIcon" [size]="20" />
            </div>
            <span class="text-xl font-bold tracking-tight text-slate-900">Gately</span>
          </a>

          <nav class="hidden md:flex items-center gap-1">
            <a
              routerLink="/events"
              routerLinkActive="bg-indigo-50 text-indigo-700"
              class="inline-flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 transition"
            >
              <lucide-icon [img]="CalendarIcon" [size]="16" />
              Eventos
            </a>

            @if (auth.isParticipant()) {
              <a
                routerLink="/my-tickets"
                routerLinkActive="bg-indigo-50 text-indigo-700"
                class="inline-flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 transition"
              >
                <lucide-icon [img]="TicketIcon" [size]="16" />
                Meus Ingressos
              </a>
            }

            @if (auth.isOrganizer()) {
              <a
                routerLink="/organizer"
                routerLinkActive="bg-indigo-50 text-indigo-700"
                class="inline-flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 transition"
              >
                <lucide-icon [img]="DashboardIcon" [size]="16" />
                Organizador
              </a>
            }

            @if (auth.isStaff() || auth.isOrganizer()) {
              <a
                routerLink="/staff/checkin"
                routerLinkActive="bg-indigo-50 text-indigo-700"
                class="inline-flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 transition"
              >
                <lucide-icon [img]="QrCodeIcon" [size]="16" />
                Portaria (QR)
              </a>
            }
          </nav>

          <div class="hidden md:flex items-center gap-3">
            @if (auth.user(); as user) {
              <div class="text-right leading-tight">
                <p class="text-sm font-semibold text-slate-800">{{ user.name }}</p>
                <span class="inline-block text-[11px] font-semibold uppercase tracking-wide text-indigo-600">
                  {{ roleLabel(user.role) }}
                </span>
              </div>
              <button
                type="button"
                (click)="auth.logout()"
                class="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 transition cursor-pointer"
              >
                <lucide-icon [img]="LogOutIcon" [size]="16" />
                Sair
              </button>
            } @else {
              <a
                routerLink="/login"
                class="inline-flex items-center gap-1.5 rounded-lg px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 transition"
              >
                <lucide-icon [img]="LogInIcon" [size]="16" />
                Entrar
              </a>
              <a
                routerLink="/register"
                class="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 transition"
              >
                <lucide-icon [img]="UserPlusIcon" [size]="16" />
                Criar Conta
              </a>
            }
          </div>

          <button
            type="button"
            (click)="mobileOpen.set(!mobileOpen())"
            class="md:hidden rounded-lg p-2 text-slate-600 hover:bg-slate-100 cursor-pointer"
            aria-label="Abrir menu"
          >
            <lucide-icon [img]="mobileOpen() ? XIcon : MenuIcon" [size]="22" />
          </button>
        </div>

        @if (mobileOpen()) {
          <div class="md:hidden border-t border-slate-100 py-3 space-y-1">
            <a
              routerLink="/events"
              (click)="mobileOpen.set(false)"
              class="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100"
            >
              <lucide-icon [img]="CalendarIcon" [size]="16" />
              Eventos
            </a>
            @if (auth.isParticipant()) {
              <a
                routerLink="/my-tickets"
                (click)="mobileOpen.set(false)"
                class="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100"
              >
                <lucide-icon [img]="TicketIcon" [size]="16" />
                Meus Ingressos
              </a>
            }
            @if (auth.isOrganizer()) {
              <a
                routerLink="/organizer"
                (click)="mobileOpen.set(false)"
                class="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100"
              >
                <lucide-icon [img]="DashboardIcon" [size]="16" />
                Organizador
              </a>
            }
            @if (auth.isStaff() || auth.isOrganizer()) {
              <a
                routerLink="/staff/checkin"
                (click)="mobileOpen.set(false)"
                class="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100"
              >
                <lucide-icon [img]="QrCodeIcon" [size]="16" />
                Portaria (QR)
              </a>
            }

            <div class="pt-2 mt-2 border-t border-slate-100">
              @if (auth.user(); as user) {
                <div class="px-3 py-1.5 text-xs text-slate-500">
                  Conectado como <strong class="text-slate-800">{{ user.name }}</strong> ({{ roleLabel(user.role) }})
                </div>
                <button
                  type="button"
                  (click)="mobileOpen.set(false); auth.logout()"
                  class="w-full flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium text-rose-600 hover:bg-rose-50 cursor-pointer"
                >
                  <lucide-icon [img]="LogOutIcon" [size]="16" />
                  Sair
                </button>
              } @else {
                <div class="flex gap-2 px-2">
                  <a
                    routerLink="/login"
                    (click)="mobileOpen.set(false)"
                    class="flex-1 text-center rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-700"
                  >
                    Entrar
                  </a>
                  <a
                    routerLink="/register"
                    (click)="mobileOpen.set(false)"
                    class="flex-1 text-center rounded-lg bg-indigo-600 px-3 py-2 text-sm font-semibold text-white"
                  >
                    Criar Conta
                  </a>
                </div>
              }
            </div>
          </div>
        }
      </div>
    </header>
  `,
})
export class NavbarComponent {
  readonly auth = inject(AuthService);
  readonly mobileOpen = signal(false);

  readonly QrCodeIcon = QrCode;
  readonly CalendarIcon = Calendar;
  readonly TicketIcon = Ticket;
  readonly DashboardIcon = LayoutDashboard;
  readonly LogInIcon = LogIn;
  readonly LogOutIcon = LogOut;
  readonly UserPlusIcon = UserPlus;
  readonly MenuIcon = Menu;
  readonly XIcon = X;

  roleLabel(role: Role): string {
    switch (role) {
      case 'ORGANIZER':
        return 'Organizador';
      case 'STAFF':
        return 'Portaria (Staff)';
      default:
        return 'Participante';
    }
  }
}