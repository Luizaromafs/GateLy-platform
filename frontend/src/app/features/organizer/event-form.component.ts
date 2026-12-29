import { Component, OnInit, inject, input, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AlertCircle, ArrowLeft, Image, LucideAngularModule, Save } from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { EventService } from '../../core/services/event.service';
import { ToastService } from '../../core/services/toast.service';
import { fromDateTimeLocalInput, toDateTimeLocalInput } from '../../core/utils/format.utils';

function safeHttpUrlValidator(control: AbstractControl<string>): ValidationErrors | null {
  const raw = (control.value ?? '').trim();
  if (!raw) return null;
  if (/[\s\u0000-\u001F]/.test(raw)) return { unsafeUrl: true };

  let parsed: URL;
  try {
    parsed = new URL(raw);
  } catch {
    return { unsafeUrl: true };
  }

  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    return { unsafeUrl: true };
  }
  if (parsed.username || parsed.password) {
    return { unsafeUrl: true };
  }

  const host = parsed.hostname.toLowerCase();
  if (
    host === 'localhost' ||
    host.endsWith('.localhost') ||
    host.endsWith('.local') ||
    host.endsWith('.internal') ||
    host === '0.0.0.0' ||
    host === '::1' ||
    host === '[::1]'
  ) {
    return { unsafeUrl: true };
  }

  const ipv4 = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(host);
  if (ipv4) {
    const a = Number(ipv4[1]);
    const b = Number(ipv4[2]);
    if (
      a === 0 ||
      a === 10 ||
      a === 127 ||
      (a === 169 && b === 254) ||
      (a === 172 && b >= 16 && b <= 31) ||
      (a === 192 && b === 168)
    ) {
      return { unsafeUrl: true };
    }
  }

  return null;
}

@Component({
  selector: 'app-event-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LucideAngularModule],
  template: `
    <div class="max-w-3xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <a
        routerLink="/organizer"
        class="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-indigo-600 mb-6"
      >
        <lucide-icon [img]="ArrowLeftIcon" [size]="16" />
        Voltar ao painel
      </a>

      <div class="bg-white rounded-2xl border border-slate-200 shadow-xs p-6 sm:p-8">
        <h1 class="text-2xl font-extrabold text-slate-900">
          {{ isEditMode() ? 'Editar Evento' : 'Criar Novo Evento' }}
        </h1>
        <p class="mt-1 text-sm text-slate-500">
          {{
            isEditMode()
              ? 'Atualize as informações do seu evento.'
              : 'O evento será criado em rascunho; depois configure os lotes e publique quando estiver pronto.'
          }}
        </p>

        @if (errorMessage()) {
          <div class="mt-5 flex items-start gap-2.5 rounded-xl bg-rose-50 border border-rose-200 p-3.5 text-sm text-rose-700">
            <lucide-icon [img]="AlertIcon" [size]="18" class="shrink-0 mt-0.5" />
            <span>{{ errorMessage() }}</span>
          </div>
        }

        <form [formGroup]="form" (ngSubmit)="onSubmit()" class="mt-6 space-y-5">
          <div>
            <label for="title" class="block text-sm font-medium text-slate-700 mb-1.5">Título do evento *</label>
            <input
              id="title"
              type="text"
              formControlName="title"
              placeholder="Ex.: Gately Tech Summit 2027"
              class="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
            />
            @if (form.controls.title.touched && form.controls.title.invalid) {
              <p class="mt-1 text-xs text-rose-600">Informe um título entre 3 e 200 caracteres.</p>
            }
          </div>

          <div>
            <label for="location" class="block text-sm font-medium text-slate-700 mb-1.5">Local *</label>
            <input
              id="location"
              type="text"
              formControlName="location"
              placeholder="Ex.: Centro de Convenções Paulista, São Paulo - SP"
              class="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
            />
            @if (form.controls.location.touched && form.controls.location.invalid) {
              <p class="mt-1 text-xs text-rose-600">Informe o local do evento.</p>
            }
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="startsAt" class="block text-sm font-medium text-slate-700 mb-1.5">Início *</label>
              <input
                id="startsAt"
                type="datetime-local"
                formControlName="startsAt"
                class="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
              />
            </div>

            <div>
              <label for="endsAt" class="block text-sm font-medium text-slate-700 mb-1.5">Término *</label>
              <input
                id="endsAt"
                type="datetime-local"
                formControlName="endsAt"
                class="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
              />
            </div>
          </div>

          <div>
            <label for="bannerUrl" class="block text-sm font-medium text-slate-700 mb-1.5">URL do Banner (opcional)</label>
            <div class="relative">
              <lucide-icon [img]="ImageIcon" [size]="17" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                id="bannerUrl"
                type="url"
                formControlName="bannerUrl"
                placeholder="https://images.unsplash.com/..."
                class="w-full rounded-xl border border-slate-300 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
              />
            </div>
            @if (form.controls.bannerUrl.touched && form.controls.bannerUrl.hasError('unsafeUrl')) {
              <p class="mt-1 text-xs text-rose-600">
                Informe uma URL pública válida iniciando com http:// ou https:// (endereços locais ou privados não são permitidos).
              </p>
            }
            @if (form.controls.bannerUrl.value && form.controls.bannerUrl.valid) {
              <div class="mt-3 aspect-[21/9] rounded-xl overflow-hidden border border-slate-200 bg-slate-100">
                <img [src]="form.controls.bannerUrl.value" alt="Pré-visualização do banner" referrerpolicy="no-referrer" class="w-full h-full object-cover" />
              </div>
            }
          </div>

          <div>
            <label for="description" class="block text-sm font-medium text-slate-700 mb-1.5">Descrição</label>
            <textarea
              id="description"
              rows="5"
              formControlName="description"
              placeholder="Descreva a programação, palestrantes e informações importantes..."
              class="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none"
            ></textarea>
          </div>

          <div class="pt-2 flex items-center justify-end gap-3">
            <a
              routerLink="/organizer"
              class="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancelar
            </a>
            <button
              type="submit"
              [disabled]="submitting()"
              class="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60 transition cursor-pointer"
            >
              <lucide-icon [img]="SaveIcon" [size]="17" />
              {{ submitting() ? 'Salvando...' : isEditMode() ? 'Salvar alterações' : 'Criar evento' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  `,
})
export class EventFormComponent implements OnInit {
  readonly id = input<string | undefined>(undefined);

  private readonly fb = inject(FormBuilder);
  private readonly eventService = inject(EventService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly ArrowLeftIcon = ArrowLeft;
  readonly SaveIcon = Save;
  readonly ImageIcon = Image;
  readonly AlertIcon = AlertCircle;

  readonly isEditMode = signal(false);
  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(200)]],
    location: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(255)]],
    startsAt: ['', [Validators.required]],
    endsAt: ['', [Validators.required]],
    bannerUrl: ['', [Validators.maxLength(500), safeHttpUrlValidator]],
    description: ['', [Validators.maxLength(5000)]],
  });

  ngOnInit(): void {
    const eventId = this.id();
    if (eventId) {
      this.isEditMode.set(true);
      this.eventService.getEventById(eventId).subscribe({
        next: (ev) => {
          this.form.patchValue({
            title: ev.title,
            location: ev.location,
            startsAt: toDateTimeLocalInput(ev.startsAt),
            endsAt: toDateTimeLocalInput(ev.endsAt),
            bannerUrl: ev.bannerUrl ?? '',
            description: ev.description ?? '',
          });
        },
        error: (err) => {
          this.toast.error('Evento não encontrado', this.auth.extractErrorMessage(err));
          void this.router.navigate(['/organizer']);
        },
      });
    }
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const v = this.form.getRawValue();
    if (new Date(v.endsAt) <= new Date(v.startsAt)) {
      this.errorMessage.set('A data/hora de término deve ser posterior à data/hora de início.');
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    const payload = {
      title: v.title.trim(),
      location: v.location.trim(),
      description: v.description.trim() || null,
      bannerUrl: v.bannerUrl.trim() || null,
      startsAt: fromDateTimeLocalInput(v.startsAt),
      endsAt: fromDateTimeLocalInput(v.endsAt),
    };

    const eventId = this.id();
    const request$ = eventId
      ? this.eventService.updateEvent(eventId, payload)
      : this.eventService.createEvent(payload);

    request$.subscribe({
      next: (saved) => {
        this.submitting.set(false);
        this.toast.success(
          eventId ? 'Evento atualizado!' : 'Evento criado!',
          'Agora configure seus lotes no dashboard.'
        );
        void this.router.navigate(['/organizer/events', saved.id, 'dashboard']);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(this.auth.extractErrorMessage(err, 'Erro ao salvar evento.'));
      },
    });
  }
}