import { Component, OnInit, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import {
  ArrowLeft,
  Calendar,
  CheckCircle2,
  Clock,
  LucideAngularModule,
  MapPin,
  Ticket,
  User,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { BatchResponse, EventResponse } from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { RegistrationService } from '../../core/services/registration.service';
import { ToastService } from '../../core/services/toast.service';
import { formatCurrencyBRL, formatDateTimeBR } from '../../core/utils/format.utils';

@Component({
  selector: 'app-event-detail',
  standalone: true,
  imports: [RouterLink, LucideAngularModule],
  template: `
    <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <a
        routerLink="/events"
        class="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-indigo-600 mb-6"
      >
        <lucide-icon [img]="ArrowLeftIcon" [size]="16" />
        Voltar ao catálogo
      </a>

      @if (loading()) {
        <div class="bg-white rounded-2xl border border-slate-200 p-8 animate-pulse space-y-4">
          <div class="aspect-[21/9] bg-slate-200 rounded-xl"></div>
          <div class="h-7 bg-slate-200 rounded w-2/3"></div>
          <div class="h-4 bg-slate-200 rounded w-1/2"></div>
        </div>
      } @else if (event(); as ev) {
        <div class="bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-xs">
          <div class="aspect-[21/9] bg-gradient-to-br from-indigo-600 to-violet-700 relative">
            @if (ev.bannerUrl) {
              <img [src]="ev.bannerUrl" [alt]="ev.title" referrerpolicy="no-referrer" class="w-full h-full object-cover" />
            } @else {
              <div class="w-full h-full flex items-center justify-center text-white/80">
                <lucide-icon [img]="TicketIcon" [size]="56" />
              </div>
            }
          </div>

          <div class="p-6 sm:p-8">
            <h1 class="text-2xl sm:text-3xl font-extrabold text-slate-900">{{ ev.title }}</h1>

            <div class="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm text-slate-600">
              <div class="flex items-center gap-2 bg-slate-50 rounded-xl p-3">
                <lucide-icon [img]="CalendarIcon" [size]="18" class="text-indigo-600 shrink-0" />
                <div>
                  <p class="text-xs text-slate-500">Início</p>
                  <p class="font-semibold text-slate-800">{{ formatDate(ev.startsAt) }}</p>
                </div>
              </div>
              <div class="flex items-center gap-2 bg-slate-50 rounded-xl p-3">
                <lucide-icon [img]="ClockIcon" [size]="18" class="text-indigo-600 shrink-0" />
                <div>
                  <p class="text-xs text-slate-500">Término</p>
                  <p class="font-semibold text-slate-800">{{ formatDate(ev.endsAt) }}</p>
                </div>
              </div>
              <div class="flex items-center gap-2 bg-slate-50 rounded-xl p-3">
                <lucide-icon [img]="MapPinIcon" [size]="18" class="text-indigo-600 shrink-0" />
                <div class="min-w-0">
                  <p class="text-xs text-slate-500">Local</p>
                  <p class="font-semibold text-slate-800 truncate">{{ ev.location }}</p>
                </div>
              </div>
            </div>

            <div class="mt-4 inline-flex items-center gap-1.5 text-xs text-slate-500">
              <lucide-icon [img]="UserIcon" [size]="14" />
              Organizado por <strong class="text-slate-700">{{ ev.organizerName }}</strong>
            </div>

            @if (ev.description) {
              <div class="mt-6 pt-6 border-t border-slate-100">
                <h2 class="text-base font-bold text-slate-900 mb-2">Sobre o evento</h2>
                <p class="text-sm text-slate-600 whitespace-pre-line leading-relaxed">{{ ev.description }}</p>
              </div>
            }

            <div class="mt-8 pt-6 border-t border-slate-100">
              <div class="flex items-center justify-between mb-4">
                <h2 class="text-lg font-bold text-slate-900">Lotes disponíveis</h2>
                @if (confirmedRegistrationId()) {
                  <a
                    routerLink="/my-tickets"
                    class="inline-flex items-center gap-1.5 text-sm font-semibold text-emerald-700 hover:underline"
                  >
                    <lucide-icon [img]="CheckIcon" [size]="16" />
                    Ver em Meus Ingressos
                  </a>
                }
              </div>

              @if (ev.batches.length === 0) {
                <p class="text-sm text-slate-500 bg-slate-50 rounded-xl p-4">
                  Nenhum lote configurado para este evento no momento.
                </p>
              } @else {
                <div class="space-y-3">
                  @for (batch of ev.batches; track batch.id) {
                    <div class="rounded-xl border border-slate-200 p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 hover:border-indigo-200 transition">
                      <div class="flex-1 min-w-0">
                        <div class="flex flex-wrap items-center gap-2">
                          <h3 class="font-bold text-slate-900">{{ batch.name }}</h3>
                          <span class="rounded-full px-2.5 py-0.5 text-xs font-semibold" [class]="batchBadgeClass(batch)">
                            {{ batchStatusLabel(batch) }}
                          </span>
                        </div>
                        <p class="mt-1 text-xs text-slate-500">
                          Vendas: {{ formatDate(batch.startsAt) }} até {{ formatDate(batch.endsAt) }}
                        </p>

                        <div class="mt-3 max-w-xs">
                          <div class="flex justify-between text-xs text-slate-500 mb-1">
                            <span>{{ batch.soldCount }}/{{ batch.capacity }} preenchidas</span>
                            <span class="font-medium">{{ batch.remainingSlots }} restantes</span>
                          </div>
                          <div class="h-2 rounded-full bg-slate-100 overflow-hidden">
                            <div
                              class="h-full rounded-full transition-all"
                              [class]="batch.soldOut ? 'bg-rose-500' : 'bg-indigo-600'"
                              [style.width.%]="occupancyPercent(batch)"
                            ></div>
                          </div>
                        </div>
                      </div>

                      <div class="flex sm:flex-col items-center sm:items-end justify-between gap-3 shrink-0">
                        <p class="text-xl font-extrabold text-slate-900">{{ formatPrice(batch.priceCents) }}</p>
                        <button
                          type="button"
                          [disabled]="!canRegister(batch) || registeringBatchId() === batch.id"
                          (click)="onRegister(batch)"
                          class="rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-indigo-700 disabled:bg-slate-200 disabled:text-slate-500 disabled:cursor-not-allowed transition cursor-pointer"
                        >
                          @if (registeringBatchId() === batch.id) {
                            Confirmando...
                          } @else if (batch.soldOut) {
                            Esgotado
                          } @else {
                            Inscrever-se
                          }
                        </button>
                      </div>
                    </div>
                  }
                </div>
              }
            </div>
          </div>
        </div>
      } @else {
        <div class="text-center py-16 bg-white rounded-2xl border border-slate-200">
          <p class="text-slate-600 font-medium">Evento não encontrado.</p>
        </div>
      }
    </div>
  `,
})
export class EventDetailComponent implements OnInit {
  readonly id = input.required<string>();

  private readonly eventService = inject(EventService);
  private readonly registrationService = inject(RegistrationService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly ArrowLeftIcon = ArrowLeft;
  readonly CalendarIcon = Calendar;
  readonly ClockIcon = Clock;
  readonly MapPinIcon = MapPin;
  readonly TicketIcon = Ticket;
  readonly UserIcon = User;
  readonly CheckIcon = CheckCircle2;

  readonly event = signal<EventResponse | null>(null);
  readonly loading = signal(true);
  readonly registeringBatchId = signal<string | null>(null);
  readonly confirmedRegistrationId = signal<string | null>(null);

  formatDate = formatDateTimeBR;
  formatPrice = formatCurrencyBRL;

  ngOnInit(): void {
    this.loadEvent();
  }

  loadEvent(): void {
    this.loading.set(true);
    this.eventService.getEventById(this.id()).subscribe({
      next: (data) => {
        this.event.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.event.set(null);
      },
    });
  }

  occupancyPercent(batch: BatchResponse): number {
    return Math.min(100, Math.round((batch.soldCount / Math.max(1, batch.capacity)) * 100));
  }

  isWithinWindow(batch: BatchResponse): boolean {
    const now = Date.now();
    return now >= new Date(batch.startsAt).getTime() && now <= new Date(batch.endsAt).getTime();
  }

  canRegister(batch: BatchResponse): boolean {
    return !batch.soldOut && this.isWithinWindow(batch);
  }

  batchStatusLabel(batch: BatchResponse): string {
    if (batch.soldOut) return 'Esgotado';
    const now = Date.now();
    if (now < new Date(batch.startsAt).getTime()) return 'Em breve';
    if (now > new Date(batch.endsAt).getTime()) return 'Vendas encerradas';
    return 'Disponível';
  }

  batchBadgeClass(batch: BatchResponse): string {
    if (batch.soldOut) return 'bg-rose-100 text-rose-700';
    if (!this.isWithinWindow(batch)) return 'bg-slate-100 text-slate-600';
    return 'bg-emerald-100 text-emerald-700';
  }

  onRegister(batch: BatchResponse): void {
    if (!this.auth.isAuthenticated()) {
      this.toast.info('Faça login para se inscrever', 'Entre como participante para garantir sua vaga.');
      void this.router.navigate(['/login'], { queryParams: { redirect: `/events/${this.id()}` } });
      return;
    }

    if (!this.auth.isParticipant()) {
      this.toast.warning(
        'Perfil incompatível',
        'Apenas contas com perfil PARTICIPANT podem realizar inscrições em lotes.'
      );
      return;
    }

    this.registeringBatchId.set(batch.id);
    this.registrationService.registerInBatch(batch.id).subscribe({
      next: (reg) => {
        this.registeringBatchId.set(null);
        this.confirmedRegistrationId.set(reg.id);
        this.toast.success(
          'Inscrição confirmada!',
          'Seu ingresso com QR Code foi enviado por e-mail e já está em Meus Ingressos.'
        );
        this.loadEvent();
      },
      error: (err) => {
        this.registeringBatchId.set(null);
        this.toast.error(
          'Não foi possível concluir a inscrição',
          this.auth.extractErrorMessage(err, 'Verifique a disponibilidade do lote.')
        );
        this.loadEvent();
      },
    });
  }
}