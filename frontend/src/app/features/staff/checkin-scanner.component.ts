import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Html5Qrcode } from 'html5-qrcode';
import {
  AlertTriangle,
  Camera,
  CameraOff,
  CheckCircle2,
  Keyboard,
  LucideAngularModule,
  QrCode,
  RefreshCw,
  XCircle,
} from 'lucide-angular';
import { ApiErrorResponse, EventResponse } from '../../core/models/api.models';
import { CheckInService } from '../../core/services/checkin.service';
import { ToastService } from '../../core/services/toast.service';
import { formatDateTimeBR, formatTimeBR } from '../../core/utils/format.utils';

type FeedbackKind = 'GREEN' | 'YELLOW' | 'RED';

interface ScanFeedback {
  kind: FeedbackKind;
  headline: string;
  participantName?: string;
  batchName?: string;
  timestampLabel?: string;
  detailMessage: string;
  scannedAt: string;
}

@Component({
  selector: 'app-checkin-scanner',
  standalone: true,
  imports: [FormsModule, LucideAngularModule],
  template: `
    <div class="max-w-3xl mx-auto px-4 sm:px-6 py-6 sm:py-8">
      <div class="flex flex-wrap items-center justify-between gap-3 mb-6">
        <div>
          <h1 class="text-2xl font-extrabold text-slate-900 flex items-center gap-2">
            <lucide-icon [img]="QrCodeIcon" [size]="26" class="text-indigo-600" />
            Scanner de Portaria
          </h1>
          <p class="text-sm text-slate-500 mt-0.5">
            Selecione o evento e aponte a câmera para o QR Code do participante.
          </p>
        </div>

        <button
          type="button"
          (click)="loadEvents()"
          class="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
        >
          <lucide-icon [img]="RefreshIcon" [size]="15" />
          Atualizar eventos
        </button>
      </div>

      <!-- Seletor de Evento -->
      <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs mb-5">
        <label for="eventSelect" class="block text-xs font-bold uppercase tracking-wide text-slate-500 mb-2">
          Evento em operação na portaria
        </label>
        @if (loadingEvents()) {
          <div class="h-11 rounded-xl bg-slate-100 animate-pulse"></div>
        } @else if (events().length === 0) {
          <p class="text-sm text-amber-800 bg-amber-50 border border-amber-200 rounded-xl p-3.5">
            Nenhum evento publicado disponível para sua conta. Peça ao organizador para publicar o evento e associar seu e-mail como STAFF.
          </p>
        } @else {
          <select
            id="eventSelect"
            [ngModel]="selectedEventId()"
            (ngModelChange)="selectedEventId.set($event)"
            class="w-full rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-900 focus:border-indigo-500 outline-none"
          >
            @for (ev of events(); track ev.id) {
              <option [value]="ev.id">{{ ev.title }} — {{ ev.location }}</option>
            }
          </select>
        }
      </div>

      <!-- Câmera / Leitor QR Code -->
      <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs mb-5">
        <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
          <h2 class="text-sm font-bold text-slate-800">Leitura pela Câmera</h2>
          @if (!cameraActive()) {
            <button
              type="button"
              [disabled]="!selectedEventId() || startingCamera()"
              (click)="startCamera()"
              class="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 transition cursor-pointer"
            >
              <lucide-icon [img]="CameraIcon" [size]="17" />
              {{ startingCamera() ? 'Abrindo câmera...' : 'Ativar Câmera' }}
            </button>
          } @else {
            <button
              type="button"
              (click)="stopCamera()"
              class="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700 transition cursor-pointer"
            >
              <lucide-icon [img]="CameraOffIcon" [size]="17" />
              Pausar Câmera
            </button>
          }
        </div>

        <div class="relative rounded-2xl overflow-hidden bg-slate-900 min-h-[280px] flex items-center justify-center">
          <div id="gately-qr-reader" class="w-full"></div>
          @if (!cameraActive()) {
            <div class="absolute inset-0 flex flex-col items-center justify-center text-slate-300 p-6 text-center pointer-events-none">
              <lucide-icon [img]="CameraIcon" [size]="44" class="mb-3 opacity-60" />
              <p class="text-sm font-medium">Clique em "Ativar Câmera" para iniciar a leitura contínua de QR Codes.</p>
              <p class="text-xs text-slate-400 mt-1">Funciona na câmera traseira de celulares e em webcams.</p>
            </div>
          }
        </div>

        @if (cameraError()) {
          <p class="mt-3 text-xs text-rose-600 bg-rose-50 border border-rose-200 rounded-xl p-3">
            {{ cameraError() }}
          </p>
        }

        <!-- Entrada Manual (Fallback) -->
        <div class="mt-5 pt-5 border-t border-slate-100">
          <label class="flex items-center gap-1.5 text-xs font-semibold text-slate-600 mb-2">
            <lucide-icon [img]="KeyboardIcon" [size]="14" />
            Validação manual por código do ingresso (fallback)
          </label>
          <form (ngSubmit)="submitManualToken()" class="flex gap-2">
            <input
              type="text"
              [(ngModel)]="manualToken"
              name="manualToken"
              placeholder="Cole o token do QR Code (ex.: GTL-...)"
              class="flex-1 rounded-xl border border-slate-300 px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
            />
            <button
              type="submit"
              [disabled]="!selectedEventId() || !manualToken.trim() || processing()"
              class="rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-600 disabled:opacity-50 transition cursor-pointer"
            >
              Validar
            </button>
          </form>
        </div>
      </div>

      <!-- Histórico recente -->
      @if (history().length > 0) {
        <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
          <h2 class="text-sm font-bold text-slate-800 mb-3">Últimas leituras</h2>
          <div class="space-y-2">
            @for (item of history(); track item.scannedAt) {
              <div class="flex items-center justify-between gap-3 rounded-xl border border-slate-100 px-3.5 py-2.5 text-xs">
                <div class="flex items-center gap-2.5 min-w-0">
                  <span
                    class="h-2.5 w-2.5 rounded-full shrink-0"
                    [class]="
                      item.kind === 'GREEN'
                        ? 'bg-emerald-500'
                        : item.kind === 'YELLOW'
                          ? 'bg-amber-500'
                          : 'bg-rose-500'
                    "
                  ></span>
                  <div class="min-w-0">
                    <p class="font-semibold text-slate-800 truncate">
                      {{ item.participantName || item.headline }}
                    </p>
                    <p class="text-slate-500 truncate">{{ item.detailMessage }}</p>
                  </div>
                </div>
                <span class="shrink-0 font-mono text-slate-400">{{ formatTime(item.scannedAt) }}</span>
              </div>
            }
          </div>
        </div>
      }
    </div>

    <!-- FEEDBACK EM TELA CHEIA (VERDE / AMARELO / VERMELHO) -->
    @if (feedback(); as fb) {
      <div
        class="fixed inset-0 z-50 flex flex-col items-center justify-center p-6 text-white text-center transition-colors"
        [class]="
          fb.kind === 'GREEN'
            ? 'bg-emerald-600'
            : fb.kind === 'YELLOW'
              ? 'bg-amber-500'
              : 'bg-rose-600'
        "
        (click)="dismissFeedback()"
      >
        <div class="max-w-md w-full space-y-5">
          <div class="mx-auto h-24 w-24 rounded-full bg-white/20 flex items-center justify-center">
            <lucide-icon
              [img]="fb.kind === 'GREEN' ? CheckIcon : fb.kind === 'YELLOW' ? AlertIcon : XCircleIcon"
              [size]="56"
            />
          </div>

          <h2 class="text-3xl sm:text-4xl font-black tracking-tight uppercase">{{ fb.headline }}</h2>

          @if (fb.participantName) {
            <div class="rounded-2xl bg-black/15 px-5 py-4 space-y-1">
              <p class="text-xs uppercase tracking-wider opacity-80">Participante</p>
              <p class="text-2xl font-bold">{{ fb.participantName }}</p>
              @if (fb.batchName) {
                <p class="text-sm opacity-90">{{ fb.batchName }}</p>
              }
            </div>
          }

          <p class="text-lg font-medium leading-snug">{{ fb.detailMessage }}</p>

          @if (fb.timestampLabel) {
            <p class="text-sm font-semibold bg-white/15 inline-block rounded-full px-4 py-1.5">
              {{ fb.timestampLabel }}
            </p>
          }

          <div class="pt-4">
            <button
              type="button"
              (click)="dismissFeedback(); $event.stopPropagation()"
              class="w-full sm:w-auto rounded-2xl bg-white px-8 py-3.5 text-base font-bold shadow-lg cursor-pointer"
              [class]="
                fb.kind === 'GREEN'
                  ? 'text-emerald-700'
                  : fb.kind === 'YELLOW'
                    ? 'text-amber-700'
                    : 'text-rose-700'
              "
            >
              Próximo Ingresso
            </button>
          </div>
        </div>
      </div>
    }
  `,
})
export class CheckInScannerComponent implements OnInit, OnDestroy {
  private readonly checkInService = inject(CheckInService);
  private readonly toast = inject(ToastService);

  readonly QrCodeIcon = QrCode;
  readonly CameraIcon = Camera;
  readonly CameraOffIcon = CameraOff;
  readonly KeyboardIcon = Keyboard;
  readonly RefreshIcon = RefreshCw;
  readonly CheckIcon = CheckCircle2;
  readonly AlertIcon = AlertTriangle;
  readonly XCircleIcon = XCircle;

  readonly events = signal<EventResponse[]>([]);
  readonly selectedEventId = signal<string>('');
  readonly loadingEvents = signal(true);
  readonly startingCamera = signal(false);
  readonly cameraActive = signal(false);
  readonly cameraError = signal<string | null>(null);
  readonly processing = signal(false);
  readonly feedback = signal<ScanFeedback | null>(null);
  readonly history = signal<ScanFeedback[]>([]);

  manualToken = '';

  private scanner: Html5Qrcode | null = null;
  private lastScannedToken = '';
  private lastScannedAt = 0;

  formatTime = formatTimeBR;

  ngOnInit(): void {
    this.loadEvents();
  }

  ngOnDestroy(): void {
    void this.stopCamera();
  }

  loadEvents(): void {
    this.loadingEvents.set(true);
    this.checkInService.getAccessibleEvents().subscribe({
      next: (list) => {
        this.events.set(list);
        this.loadingEvents.set(false);
        if (list.length > 0 && !list.some((e) => e.id === this.selectedEventId())) {
          this.selectedEventId.set(list[0].id);
        }
      },
      error: () => {
        this.loadingEvents.set(false);
        this.toast.error('Erro ao carregar eventos da portaria.');
      },
    });
  }

  async startCamera(): Promise<void> {
    if (!this.selectedEventId() || this.cameraActive()) return;
    this.startingCamera.set(true);
    this.cameraError.set(null);

    try {
      this.scanner = new Html5Qrcode('gately-qr-reader');
      const config = { fps: 10, qrbox: { width: 240, height: 240 } };

      try {
        await this.scanner.start(
          { facingMode: 'environment' },
          config,
          (decodedText) => this.handleDecodedQr(decodedText),
          () => {}
        );
      } catch {
        const cameras = await Html5Qrcode.getCameras();
        if (!cameras.length) {
          throw new Error('Nenhuma câmera encontrada neste dispositivo.');
        }
        await this.scanner.start(
          cameras[0].id,
          config,
          (decodedText) => this.handleDecodedQr(decodedText),
          () => {}
        );
      }

      this.cameraActive.set(true);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Permissão de câmera negada ou dispositivo indisponível.';
      this.cameraError.set(`Não foi possível abrir a câmera: ${msg}`);
      await this.stopCamera();
    } finally {
      this.startingCamera.set(false);
    }
  }

  async stopCamera(): Promise<void> {
    if (this.scanner) {
      try {
        if (this.scanner.isScanning) {
          await this.scanner.stop();
        }
        this.scanner.clear();
      } catch {
        // Ignora erro de teardown caso a câmera já esteja encerrada
      }
      this.scanner = null;
    }
    this.cameraActive.set(false);
  }

  submitManualToken(): void {
    const token = this.manualToken.trim();
    if (!token) return;
    this.manualToken = '';
    this.validateToken(token);
  }

  dismissFeedback(): void {
    this.feedback.set(null);
  }

  private handleDecodedQr(decodedText: string): void {
    const token = decodedText.trim();
    const now = Date.now();
    if (!token || this.processing() || this.feedback() !== null) {
      return;
    }
    if (token === this.lastScannedToken && now - this.lastScannedAt < 3000) {
      return;
    }
    this.lastScannedToken = token;
    this.lastScannedAt = now;
    this.validateToken(token);
  }

  private validateToken(qrToken: string): void {
    const eventId = this.selectedEventId();
    if (!eventId) {
      this.toast.warning('Selecione um evento antes de validar ingressos.');
      return;
    }

    this.processing.set(true);
    this.checkInService.performCheckIn({ qrToken, eventId }).subscribe({
      next: (res) => {
        this.processing.set(false);
        const fb: ScanFeedback = {
          kind: 'GREEN',
          headline: 'Entrada Liberada',
          participantName: res.participantName,
          batchName: res.batchName,
          timestampLabel: `Check-in registrado às ${formatTimeBR(res.checkedInAt)}`,
          detailMessage: res.message,
          scannedAt: new Date().toISOString(),
        };
        this.showFeedback(fb);
      },
      error: (err: unknown) => {
        this.processing.set(false);
        const httpErr = err instanceof HttpErrorResponse ? err : null;
        const apiErr = httpErr?.error as Partial<ApiErrorResponse> | null;
        const details = apiErr?.details ?? [];

        const participantName = this.extractDetail(details, 'participantName');
        const previousCheckedInAt = this.extractDetail(details, 'checkedInAt');

        if (httpErr?.status === 409) {
          this.showFeedback({
            kind: 'YELLOW',
            headline: 'Ingresso Já Utilizado',
            participantName,
            timestampLabel: previousCheckedInAt
              ? `1º check-in: ${formatDateTimeBR(previousCheckedInAt)}`
              : undefined,
            detailMessage: apiErr?.message || 'Este ingresso já foi validado anteriormente.',
            scannedAt: new Date().toISOString(),
          });
        } else {
          this.showFeedback({
            kind: 'RED',
            headline: 'Entrada Negada',
            detailMessage: apiErr?.message || 'Ingresso inválido, cancelado ou pertence a outro evento.',
            scannedAt: new Date().toISOString(),
          });
        }
      },
    });
  }

  private showFeedback(fb: ScanFeedback): void {
    this.feedback.set(fb);
    this.history.update((list) => [fb, ...list].slice(0, 10));
  }

  private extractDetail(details: string[], key: string): string | undefined {
    const prefix = `${key}:`;
    const found = details.find((d) => d.startsWith(prefix));
    return found ? found.slice(prefix.length).trim() : undefined;
  }
}