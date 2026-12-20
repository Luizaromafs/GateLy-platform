import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  BarChart3,
  Calendar,
  Edit3,
  Globe,
  LucideAngularModule,
  MapPin,
  Plus,
  Trash2,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { EventResponse, EventStatus } from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { ToastService } from '../../core/services/toast.service';
import { formatDateTimeBR } from '../../core/utils/format.utils';

@Component({
  selector: 'app-organizer-events',
  standalone: true,
  imports: [RouterLink, LucideAngularModule],
  template: `
    <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-8">
        <div>
          <h1 class="text-2xl sm:text-3xl font-extrabold text-slate-900">Painel do Organizador</h1>
          <p class="mt-1 text-sm text-slate-500">
            Crie eventos, configure lotes sem overbooking e acompanhe métricas em tempo real.
          </p>
        </div>

        <a
          routerLink="/organizer/events/new"
          class="inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 transition"
        >
          <lucide-icon [img]="PlusIcon" [size]="18" />
          Novo Evento
        </a>
      </div>

      @if (loading()) {
        <div class="grid grid-cols-1 md:grid-cols-2 gap-5">
          @for (n of [1, 2]; track n) {
            <div class="h-44 rounded-2xl bg-white border border-slate-200 animate-pulse"></div>
          }
        </div>
      } @else if (events().length === 0) {
        <div class="text-center py-16 bg-white rounded-2xl border border-slate-200">
          <lucide-icon [img]="CalendarIcon" [size]="44" class="mx-auto text-slate-300 mb-3" />
          <h2 class="text-lg font-semibold text-slate-800">Nenhum evento criado ainda</h2>
          <p class="mt-1 text-sm text-slate-500">Comece criando seu primeiro evento e configurando seus lotes.</p>
          <a
            routerLink="/organizer/events/new"
            class="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            <lucide-icon [img]="PlusIcon" [size]="18" />
            Criar primeiro evento
          </a>
        </div>
      } @else {
        <div class="grid grid-cols-1 md:grid-cols-2 gap-5">
          @for (event of events(); track event.id) {
            <article class="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs flex flex-col justify-between">
              <div>
                <div class="flex items-start justify-between gap-3">
                  <h2 class="text-lg font-bold text-slate-900">{{ event.title }}</h2>
                  <span class="shrink-0 rounded-full px-2.5 py-0.5 text-xs font-semibold" [class]="statusClass(event.status)">
                    {{ statusLabel(event.status) }}
                  </span>
                </div>

                <div class="mt-3 space-y-1.5 text-xs text-slate-600">
                  <p class="flex items-center gap-1.5">
                    <lucide-icon [img]="CalendarIcon" [size]="14" class="text-indigo-600" />
                    {{ formatDate(event.startsAt) }} até {{ formatDate(event.endsAt) }}
                  </p>
                  <p class="flex items-center gap-1.5">
                    <lucide-icon [img]="MapPinIcon" [size]="14" class="text-indigo-600" />
                    {{ event.location }}
                  </p>
                </div>

                <div class="mt-4 flex flex-wrap gap-3 text-xs">
                  <span class="rounded-lg bg-slate-100 px-2.5 py-1 font-medium text-slate-700">
                    {{ event.batches.length }} {{ event.batches.length === 1 ? 'lote' : 'lotes' }}
                  </span>
                  <span class="rounded-lg bg-indigo-50 px-2.5 py-1 font-semibold text-indigo-700">
                    {{ totalSold(event) }}/{{ totalCapacity(event) }} ingressos vendidos
                  </span>
                </div>
              </div>

              <div class="mt-5 pt-4 border-t border-slate-100 flex flex-wrap items-center gap-2">
                <a
                  [routerLink]="['/organizer/events', event.id, 'dashboard']"
                  class="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-600 transition"
                >
                  <lucide-icon [img]="ChartIcon" [size]="15" />
                  Dashboard & Lotes
                </a>

                <a
                  [routerLink]="['/organizer/events', event.id, 'edit']"
                  class="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 transition"
                >
                  <lucide-icon [img]="EditIcon" [size]="15" />
                  Editar
                </a>

                @if (event.status === 'DRAFT') {
                  <button
                    type="button"
                    (click)="publish(event)"
                    [disabled]="busyId() === event.id"
                    class="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-60 transition cursor-pointer"
                  >
                    <lucide-icon [img]="GlobeIcon" [size]="15" />
                    Publicar
                  </button>
                }

                <button
                  type="button"
                  (click)="deleteEvent(event)"
                  [disabled]="busyId() === event.id"
                  class="ml-auto inline-flex items-center gap-1 rounded-xl px-2.5 py-2 text-xs font-medium text-rose-600 hover:bg-rose-50 transition cursor-pointer"
                  title="Excluir evento"
                >
                  <lucide-icon [img]="TrashIcon" [size]="15" />
                  Excluir
                </button>
              </div>
            </article>
          }
        </div>
      }
    </div>
  `,
})
export class OrganizerEventsComponent implements OnInit {
  private readonly eventService = inject(EventService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  readonly PlusIcon = Plus;
  readonly CalendarIcon = Calendar;
  readonly MapPinIcon = MapPin;
  readonly ChartIcon = BarChart3;
  readonly EditIcon = Edit3;
  readonly GlobeIcon = Globe;
  readonly TrashIcon = Trash2;

  readonly events = signal<EventResponse[]>([]);
  readonly loading = signal(true);
  readonly busyId = signal<string | null>(null);

  formatDate = formatDateTimeBR;

  ngOnInit(): void {
    this.loadEvents();
  }

  loadEvents(): void {
    this.loading.set(true);
    this.eventService.listOrganizerEvents().subscribe({
      next: (data) => {
        this.events.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.toast.error('Erro ao carregar seus eventos', this.auth.extractErrorMessage(err));
      },
    });
  }

  publish(event: EventResponse): void {
    this.busyId.set(event.id);
    this.eventService.publishEvent(event.id).subscribe({
      next: () => {
        this.busyId.set(null);
        this.toast.success('Evento publicado!', `"${event.title}" agora está visível no catálogo público.`);
        this.loadEvents();
      },
      error: (err) => {
        this.busyId.set(null);
        this.toast.error('Não foi possível publicar', this.auth.extractErrorMessage(err));
      },
    });
  }

  deleteEvent(event: EventResponse): void {
    if (!confirm(`Deseja realmente excluir o evento "${event.title}"?`)) return;
    this.busyId.set(event.id);
    this.eventService.deleteEvent(event.id).subscribe({
      next: () => {
        this.busyId.set(null);
        this.toast.success('Evento excluído com sucesso.');
        this.loadEvents();
      },
      error: (err) => {
        this.busyId.set(null);
        this.toast.error('Não foi possível excluir o evento', this.auth.extractErrorMessage(err));
      },
    });
  }

  totalSold(event: EventResponse): number {
    return event.batches.reduce((sum, b) => sum + b.soldCount, 0);
  }

  totalCapacity(event: EventResponse): number {
    return event.batches.reduce((sum, b) => sum + b.capacity, 0);
  }

  statusLabel(status: EventStatus): string {
    switch (status) {
      case 'PUBLISHED':
        return 'Publicado';
      case 'CANCELLED':
        return 'Cancelado';
      default:
        return 'Rascunho';
    }
  }

  statusClass(status: EventStatus): string {
    switch (status) {
      case 'PUBLISHED':
        return 'bg-emerald-100 text-emerald-700';
      case 'CANCELLED':
        return 'bg-rose-100 text-rose-700';
      default:
        return 'bg-amber-100 text-amber-800';
    }
  }
}