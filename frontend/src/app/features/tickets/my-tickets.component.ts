import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  Award,
  Calendar,
  CheckCircle2,
  Clock,
  Download,
  LucideAngularModule,
  MapPin,
  Maximize2,
  QrCode,
  Ticket,
  X,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { RegistrationResponse } from '../../core/models/api.models';
import { RegistrationService } from '../../core/services/registration.service';
import { ToastService } from '../../core/services/toast.service';
import { formatCurrencyBRL, formatDateTimeBR } from '../../core/utils/format.utils';

@Component({
  selector: 'app-my-tickets',
  standalone: true,
  imports: [RouterLink, LucideAngularModule],
  template: `
    <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-8">
        <div>
          <h1 class="text-2xl sm:text-3xl font-extrabold text-slate-900">Meus Ingressos</h1>
          <p class="mt-1 text-sm text-slate-500">
            Apresente o QR Code na portaria e baixe seu certificado em PDF após o check-in.
          </p>
        </div>
        <a
          routerLink="/events"
          class="inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 transition"
        >
          Explorar eventos
        </a>
      </div>

      @if (loading()) {
        <div class="space-y-4">
          @for (n of [1, 2]; track n) {
            <div class="h-44 rounded-2xl bg-white border border-slate-200 animate-pulse"></div>
          }
        </div>
      } @else if (tickets().length === 0) {
        <div class="text-center py-16 bg-white rounded-2xl border border-slate-200">
          <lucide-icon [img]="TicketIcon" [size]="44" class="mx-auto text-slate-300 mb-3" />
          <h2 class="text-lg font-semibold text-slate-800">Você ainda não possui ingressos</h2>
          <p class="mt-1 text-sm text-slate-500">Inscreva-se em um evento no catálogo para visualizar seu QR Code aqui.</p>
          <a
            routerLink="/events"
            class="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            Ver eventos disponíveis
          </a>
        </div>
      } @else {
        <div class="space-y-5">
          @for (ticket of tickets(); track ticket.id) {
            <article class="bg-white rounded-2xl border border-slate-200 shadow-xs overflow-hidden flex flex-col md:flex-row">
              <div class="flex-1 p-6 flex flex-col justify-between">
                <div>
                  <div class="flex flex-wrap items-center gap-2 mb-3">
                    @if (ticket.checkedIn) {
                      <span class="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-3 py-1 text-xs font-semibold text-emerald-800">
                        <lucide-icon [img]="CheckIcon" [size]="14" />
                        Check-in confirmado em {{ formatDate(ticket.checkedInAt) }}
                      </span>
                    } @else if (ticket.status === 'CANCELLED') {
                      <span class="inline-flex items-center gap-1 rounded-full bg-rose-100 px-3 py-1 text-xs font-semibold text-rose-700">
                        Ingresso cancelado
                      </span>
                    } @else {
                      <span class="inline-flex items-center gap-1 rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
                        <lucide-icon [img]="ClockIcon" [size]="14" />
                        Aguardando check-in
                      </span>
                    }
                    <span class="rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700">
                      {{ ticket.batchName }} • {{ formatPrice(ticket.priceCents) }}
                    </span>
                  </div>

                  <h2 class="text-xl font-bold text-slate-900">{{ ticket.eventTitle }}</h2>

                  <div class="mt-3 flex flex-wrap gap-4 text-xs text-slate-600">
                    <span class="inline-flex items-center gap-1.5">
                      <lucide-icon [img]="CalendarIcon" [size]="15" class="text-indigo-600" />
                      {{ formatDate(ticket.eventStartsAt) }}
                    </span>
                    <span class="inline-flex items-center gap-1.5">
                      <lucide-icon [img]="MapPinIcon" [size]="15" class="text-indigo-600" />
                      {{ ticket.eventLocation }}
                    </span>
                  </div>
                </div>

                <div class="mt-5 pt-4 border-t border-slate-100 flex flex-wrap items-center gap-3">
                  <button
                    type="button"
                    [disabled]="!ticket.checkedIn || downloadingCertId() === ticket.id"
                    (click)="downloadCertificate(ticket)"
                    class="inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition cursor-pointer"
                    [class]="
                      ticket.checkedIn
                        ? 'bg-emerald-600 text-white hover:bg-emerald-700 shadow-xs'
                        : 'bg-slate-100 text-slate-400 cursor-not-allowed'
                    "
                    [title]="
                      ticket.checkedIn
                        ? 'Baixar certificado de participação em PDF'
                        : 'Disponível somente após o check-in na portaria'
                    "
                  >
                    <lucide-icon [img]="ticket.checkedIn ? DownloadIcon : AwardIcon" [size]="16" />
                    {{
                      downloadingCertId() === ticket.id
                        ? 'Gerando PDF...'
                        : ticket.checkedIn
                          ? 'Baixar Certificado (PDF)'
                          : 'Certificado liberado após check-in'
                    }}
                  </button>

                  @if (qrUrls()[ticket.id]) {
                    <button
                      type="button"
                      (click)="expandedTicket.set(ticket)"
                      class="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                    >
                      <lucide-icon [img]="MaximizeIcon" [size]="15" />
                      Ampliar QR Code
                    </button>
                  }
                </div>
              </div>

              <div class="md:w-56 bg-slate-50 border-t md:border-t-0 md:border-l border-dashed border-slate-200 p-5 flex flex-col items-center justify-center">
                @if (qrUrls()[ticket.id]; as qrSrc) {
                  <img
                    [src]="qrSrc"
                    [alt]="'QR Code do ingresso ' + ticket.eventTitle"
                    width="156"
                    height="156"
                    class="w-36 h-36 rounded-xl bg-white p-2 border border-slate-200 shadow-xs cursor-pointer"
                    (click)="expandedTicket.set(ticket)"
                  />
                  <span class="mt-2 text-[11px] font-mono text-slate-500 truncate max-w-[160px]" [title]="ticket.qrToken">
                    {{ ticket.qrToken }}
                  </span>
                } @else {
                  <div class="w-36 h-36 rounded-xl bg-slate-200/70 flex items-center justify-center text-slate-400">
                    <lucide-icon [img]="QrCodeIcon" [size]="40" />
                  </div>
                }
              </div>
            </article>
          }
        </div>
      }
    </div>

    @if (expandedTicket(); as modalTicket) {
      <div
        class="fixed inset-0 z-50 bg-slate-900/75 backdrop-blur-xs flex items-center justify-center p-4"
        (click)="expandedTicket.set(null)"
      >
        <div
          class="bg-white rounded-3xl max-w-sm w-full p-6 text-center shadow-2xl relative"
          (click)="$event.stopPropagation()"
        >
          <button
            type="button"
            (click)="expandedTicket.set(null)"
            class="absolute top-4 right-4 rounded-full p-2 text-slate-500 hover:bg-slate-100 cursor-pointer"
            aria-label="Fechar modal"
          >
            <lucide-icon [img]="XIcon" [size]="20" />
          </button>
          <p class="text-xs font-semibold uppercase tracking-wider text-indigo-600">Ingresso Gately</p>
          <h3 class="mt-1 text-lg font-bold text-slate-900">{{ modalTicket.eventTitle }}</h3>
          <p class="text-xs text-slate-500">{{ modalTicket.batchName }}</p>
          @if (qrUrls()[modalTicket.id]; as bigQr) {
            <img [src]="bigQr" [alt]="modalTicket.eventTitle" class="mx-auto my-5 w-64 h-64 rounded-2xl border border-slate-200 p-2" />
          }
          <p class="text-xs font-mono bg-slate-100 rounded-lg py-2 px-3 text-slate-700 break-all">
            {{ modalTicket.qrToken }}
          </p>
        </div>
      </div>
    }
  `,
})
export class MyTicketsComponent implements OnInit, OnDestroy {
  private readonly registrationService = inject(RegistrationService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  readonly TicketIcon = Ticket;
  readonly CalendarIcon = Calendar;
  readonly MapPinIcon = MapPin;
  readonly CheckIcon = CheckCircle2;
  readonly ClockIcon = Clock;
  readonly DownloadIcon = Download;
  readonly AwardIcon = Award;
  readonly QrCodeIcon = QrCode;
  readonly MaximizeIcon = Maximize2;
  readonly XIcon = X;

  readonly tickets = signal<RegistrationResponse[]>([]);
  readonly qrUrls = signal<Record<string, string>>({});
  readonly loading = signal(true);
  readonly downloadingCertId = signal<string | null>(null);
  readonly expandedTicket = signal<RegistrationResponse | null>(null);

  formatDate = formatDateTimeBR;
  formatPrice = formatCurrencyBRL;

  ngOnInit(): void {
    this.loadTickets();
  }

  ngOnDestroy(): void {
    Object.values(this.qrUrls()).forEach((url) => URL.revokeObjectURL(url));
  }

  loadTickets(): void {
    this.loading.set(true);
    this.registrationService.getMyRegistrations().subscribe({
      next: (list) => {
        this.tickets.set(list);
        this.loading.set(false);
        list
          .filter((t) => t.status === 'CONFIRMED')
          .forEach((ticket) => this.loadQrCodeImage(ticket.id));
      },
      error: (err) => {
        this.loading.set(false);
        this.toast.error('Erro ao carregar ingressos', this.auth.extractErrorMessage(err));
      },
    });
  }

  private loadQrCodeImage(registrationId: string): void {
    this.registrationService.getQrCodeBlob(registrationId).subscribe({
      next: (blob) => {
        const objectUrl = URL.createObjectURL(blob);
        this.qrUrls.update((map) => ({ ...map, [registrationId]: objectUrl }));
      },
      error: () => {
        // Placeholder permanecerá visível caso o QR não possa ser carregado
      },
    });
  }

  downloadCertificate(ticket: RegistrationResponse): void {
    if (!ticket.checkedIn) return;
    this.downloadingCertId.set(ticket.id);

    this.registrationService.getCertificateBlob(ticket.id).subscribe({
      next: (blob) => {
        this.downloadingCertId.set(null);
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `certificado-${ticket.eventTitle.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.pdf`;
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        this.toast.success('Certificado baixado!', 'Seu certificado em PDF foi gerado com sucesso.');
      },
      error: (err) => {
        this.downloadingCertId.set(null);
        this.toast.error('Erro ao baixar certificado', this.auth.extractErrorMessage(err));
      },
    });
  }
}