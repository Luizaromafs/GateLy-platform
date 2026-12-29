import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  ArrowRight,
  Calendar,
  LucideAngularModule,
  MapPin,
  Search,
  Sparkles,
  Ticket,
  X,
} from 'lucide-angular';
import { EventResponse } from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { ToastService } from '../../core/services/toast.service';
import { formatCurrencyBRL, formatDateTimeBR } from '../../core/utils/format.utils';

@Component({
  selector: 'app-event-catalog',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LucideAngularModule],
  template: `
    <section class="bg-gradient-to-br from-indigo-700 via-indigo-600 to-violet-700 text-white">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-12 sm:py-16">
        <div class="max-w-3xl">
          <div class="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-medium mb-4">
            <lucide-icon [img]="SparklesIcon" [size]="14" />
            Check-in instantâneo via QR Code • Zero overbooking
          </div>
          <h1 class="text-3xl sm:text-4xl font-extrabold tracking-tight">
            Descubra os próximos eventos no Gately
          </h1>
          <p class="mt-3 text-indigo-100 text-base sm:text-lg">
            Garanta sua vaga com confirmação imediata, ingresso com QR Code no seu e-mail e certificado digital após o check-in.
          </p>
        </div>

        <form
          [formGroup]="filterForm"
          (ngSubmit)="loadEvents()"
          class="mt-8 bg-white rounded-2xl p-3 shadow-lg grid grid-cols-1 md:grid-cols-12 gap-2.5 text-slate-900"
        >
          <div class="md:col-span-5 relative">
            <lucide-icon [img]="SearchIcon" [size]="18" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              formControlName="search"
              placeholder="Buscar por nome, tema ou descrição..."
              class="w-full rounded-xl border border-slate-200 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 outline-none"
            />
          </div>

          <div class="md:col-span-3 relative">
            <lucide-icon [img]="MapPinIcon" [size]="18" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              formControlName="location"
              placeholder="Cidade ou local"
              class="w-full rounded-xl border border-slate-200 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 outline-none"
            />
          </div>

          <div class="md:col-span-2">
            <input
              type="date"
              formControlName="fromDate"
              class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm focus:border-indigo-500 outline-none"
              aria-label="A partir da data"
            />
          </div>

          <div class="md:col-span-2 flex gap-2">
            <button
              type="submit"
              class="flex-1 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 transition cursor-pointer"
            >
              Filtrar
            </button>
            @if (hasFilters()) {
              <button
                type="button"
                (click)="clearFilters()"
                class="rounded-xl border border-slate-200 px-3 text-slate-500 hover:bg-slate-100 cursor-pointer"
                title="Limpar filtros"
              >
                <lucide-icon [img]="XIcon" [size]="18" />
              </button>
            }
          </div>
        </form>
      </div>
    </section>

    <section class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10">
      @if (loading()) {
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          @for (item of [1, 2, 3, 4, 5, 6]; track item) {
            <div class="rounded-2xl bg-white border border-slate-200 overflow-hidden animate-pulse">
              <div class="aspect-[16/9] bg-slate-200"></div>
              <div class="p-5 space-y-3">
                <div class="h-4 bg-slate-200 rounded w-1/3"></div>
                <div class="h-5 bg-slate-200 rounded w-3/4"></div>
                <div class="h-4 bg-slate-200 rounded w-1/2"></div>
              </div>
            </div>
          }
        </div>
      } @else if (events().length === 0) {
        <div class="text-center py-16 bg-white rounded-2xl border border-slate-200">
          <lucide-icon [img]="CalendarIcon" [size]="40" class="mx-auto text-slate-300 mb-3" />
          <h2 class="text-lg font-semibold text-slate-800">Nenhum evento encontrado</h2>
          <p class="mt-1 text-sm text-slate-500">
            Tente ajustar os filtros de busca ou volte em breve para conferir novidades.
          </p>
        </div>
      } @else {
        <div class="flex items-center justify-between mb-6">
          <p class="text-sm text-slate-600">
            Exibindo <strong class="text-slate-900">{{ events().length }}</strong>
            {{ events().length === 1 ? 'evento publicado' : 'eventos publicados' }}
          </p>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          @for (event of events(); track event.id) {
            <article class="group bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-xs hover:shadow-md transition flex flex-col">
              <div class="aspect-[16/9] bg-gradient-to-br from-indigo-500 to-violet-600 relative overflow-hidden">
                @if (event.bannerUrl) {
                  <img
                    [src]="event.bannerUrl"
                    [alt]="event.title"
                    loading="lazy"
                    referrerpolicy="no-referrer"
                    class="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                  />
                } @else {
                  <div class="w-full h-full flex items-center justify-center text-white/80">
                    <lucide-icon [img]="TicketIcon" [size]="44" />
                  </div>
                }
                <span class="absolute top-3 right-3 rounded-full bg-white/95 px-3 py-1 text-xs font-bold text-indigo-700 shadow-xs">
                  {{ lowestPriceLabel(event) }}
                </span>
              </div>

              <div class="p-5 flex-1 flex flex-col">
                <div class="flex items-center gap-1.5 text-xs font-semibold text-indigo-600 mb-2">
                  <lucide-icon [img]="CalendarIcon" [size]="14" />
                  {{ formatDate(event.startsAt) }}
                </div>

                <h2 class="text-lg font-bold text-slate-900 line-clamp-2 group-hover:text-indigo-600 transition">
                  {{ event.title }}
                </h2>

                @if (event.description) {
                  <p class="mt-2 text-sm text-slate-600 line-clamp-2">{{ event.description }}</p>
                }

                <div class="mt-4 pt-4 border-t border-slate-100 flex items-center justify-between gap-2 text-xs text-slate-500">
                  <span class="inline-flex items-center gap-1 truncate">
                    <lucide-icon [img]="MapPinIcon" [size]="14" class="shrink-0" />
                    <span class="truncate">{{ event.location }}</span>
                  </span>
                  <span class="shrink-0 font-semibold" [class]="totalRemaining(event) > 0 ? 'text-emerald-600' : 'text-rose-600'">
                    {{ totalRemaining(event) > 0 ? totalRemaining(event) + ' vagas' : 'Esgotado' }}
                  </span>
                </div>

                <a
                  [routerLink]="['/events', event.id]"
                  class="mt-4 inline-flex items-center justify-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-600 transition"
                >
                  Ver lotes e inscrever-se
                  <lucide-icon [img]="ArrowRightIcon" [size]="16" />
                </a>
              </div>
            </article>
          }
        </div>
      }
    </section>
  `,
})
export class EventCatalogComponent implements OnInit {
  private readonly eventService = inject(EventService);
  private readonly fb = inject(FormBuilder);
  private readonly toast = inject(ToastService);

  readonly SparklesIcon = Sparkles;
  readonly SearchIcon = Search;
  readonly MapPinIcon = MapPin;
  readonly CalendarIcon = Calendar;
  readonly TicketIcon = Ticket;
  readonly ArrowRightIcon = ArrowRight;
  readonly XIcon = X;

  readonly events = signal<EventResponse[]>([]);
  readonly loading = signal(true);

  readonly filterForm = this.fb.nonNullable.group({
    search: [''],
    location: [''],
    fromDate: [''],
  });

  ngOnInit(): void {
    this.loadEvents();
  }

  loadEvents(): void {
    this.loading.set(true);
    const { search, location, fromDate } = this.filterForm.getRawValue();
    const fromIso = fromDate ? new Date(`${fromDate}T00:00:00`).toISOString() : undefined;

    this.eventService.listPublicEvents({ search, location, from: fromIso }).subscribe({
      next: (data) => {
        this.events.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.toast.error('Erro ao carregar eventos', 'Não foi possível buscar o catálogo.');
      },
    });
  }

  hasFilters(): boolean {
    const v = this.filterForm.getRawValue();
    return Boolean(v.search.trim() || v.location.trim() || v.fromDate);
  }

  clearFilters(): void {
    this.filterForm.reset({ search: '', location: '', fromDate: '' });
    this.loadEvents();
  }

  formatDate = formatDateTimeBR;

  totalRemaining(event: EventResponse): number {
    return event.batches.reduce((acc, b) => acc + b.remainingSlots, 0);
  }

  lowestPriceLabel(event: EventResponse): string {
    if (!event.batches.length) return 'Em breve';
    const min = Math.min(...event.batches.map((b) => b.priceCents));
    return min === 0 ? 'Gratuito' : `A partir de ${formatCurrencyBRL(min)}`;
  }
}