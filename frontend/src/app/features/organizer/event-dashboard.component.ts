import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ChartConfiguration, ChartData } from 'chart.js';
import { BaseChartDirective, provideCharts, withDefaultRegisterables } from 'ng2-charts';
import {
  ArrowLeft,
  CheckCircle2,
  Edit3,
  Globe,
  LucideAngularModule,
  Percent,
  Plus,
  RefreshCw,
  ShieldCheck,
  Ticket,
  Trash2,
  UserPlus,
  Users,
  X,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import {
  BatchResponse,
  EventMetricsResponse,
  EventResponse,
  StaffMemberResponse,
} from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { ToastService } from '../../core/services/toast.service';
import {
  formatCurrencyBRL,
  formatDateTimeBR,
  fromDateTimeLocalInput,
  toDateTimeLocalInput,
} from '../../core/utils/format.utils';

@Component({
  selector: 'app-event-dashboard',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LucideAngularModule, BaseChartDirective],
  providers: [provideCharts(withDefaultRegisterables())],
  template: `
    <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div class="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <a
            routerLink="/organizer"
            class="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-indigo-600 mb-2"
          >
            <lucide-icon [img]="ArrowLeftIcon" [size]="16" />
            Meus eventos
          </a>
          @if (event(); as ev) {
            <div class="flex flex-wrap items-center gap-3">
              <h1 class="text-2xl sm:text-3xl font-extrabold text-slate-900">{{ ev.title }}</h1>
              <span
                class="rounded-full px-3 py-0.5 text-xs font-semibold"
                [class]="ev.status === 'PUBLISHED' ? 'bg-emerald-100 text-emerald-700' : 'bg-amber-100 text-amber-800'"
              >
                {{ ev.status === 'PUBLISHED' ? 'Publicado' : ev.status === 'CANCELLED' ? 'Cancelado' : 'Rascunho' }}
              </span>
            </div>
            <p class="text-sm text-slate-500 mt-1">{{ ev.location }} • {{ formatDate(ev.startsAt) }}</p>
          }
        </div>

        <div class="flex flex-wrap items-center gap-2">
          <button
            type="button"
            (click)="loadAll()"
            class="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
          >
            <lucide-icon [img]="RefreshIcon" [size]="16" />
            Atualizar
          </button>

          @if (event(); as ev) {
            <a
              [routerLink]="['/organizer/events', ev.id, 'edit']"
              class="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <lucide-icon [img]="EditIcon" [size]="16" />
              Editar Evento
            </a>
            @if (ev.status === 'DRAFT') {
              <button
                type="button"
                (click)="publishEvent()"
                class="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 cursor-pointer"
              >
                <lucide-icon [img]="GlobeIcon" [size]="16" />
                Publicar Evento
              </button>
            }
          }
        </div>
      </div>

      @if (metrics(); as m) {
        <!-- KPI Cards -->
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
          <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
            <div class="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
              Total de Inscritos
              <lucide-icon [img]="UsersIcon" [size]="18" class="text-indigo-600" />
            </div>
            <p class="mt-2 text-3xl font-extrabold text-slate-900">{{ m.totalRegistrations }}</p>
            <p class="mt-1 text-xs text-slate-500">Inscrições confirmadas</p>
          </div>

          <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
            <div class="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
              Check-ins Realizados
              <lucide-icon [img]="CheckIcon" [size]="18" class="text-emerald-600" />
            </div>
            <p class="mt-2 text-3xl font-extrabold text-slate-900">{{ m.totalCheckedIn }}</p>
            <p class="mt-1 text-xs text-slate-500">Presenças confirmadas na portaria</p>
          </div>

          <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
            <div class="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
              Taxa de Presença
              <lucide-icon [img]="PercentIcon" [size]="18" class="text-violet-600" />
            </div>
            <p class="mt-2 text-3xl font-extrabold text-slate-900">{{ m.attendanceRate }}%</p>
            <p class="mt-1 text-xs text-slate-500">Comparecimento sobre inscritos</p>
          </div>

          <div class="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
            <div class="flex items-center justify-between text-slate-500 text-xs font-semibold uppercase">
              Lotes Esgotados
              <lucide-icon [img]="TicketIcon" [size]="18" class="text-amber-600" />
            </div>
            <p class="mt-2 text-3xl font-extrabold text-slate-900">{{ m.soldOutBatches }}</p>
            <p class="mt-1 text-xs text-slate-500">De {{ m.salesByBatch.length }} lotes configurados</p>
          </div>
        </div>

        <!-- Charts (Chart.js + ng2-charts) -->
        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6 mb-8">
          <div class="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-xs">
            <h2 class="text-base font-bold text-slate-900 mb-4">Vendas por Lote</h2>
            @if (m.salesByBatch.length > 0) {
              <div class="h-64">
                <canvas
                  baseChart
                  [data]="salesChartData()"
                  [options]="barChartOptions"
                  type="bar"
                ></canvas>
              </div>
            } @else {
              <p class="text-sm text-slate-500 py-12 text-center">Crie lotes abaixo para visualizar o gráfico de vendas.</p>
            }
          </div>

          <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs">
            <h2 class="text-base font-bold text-slate-900 mb-4">Taxa de Comparecimento</h2>
            @if (m.totalRegistrations > 0) {
              <div class="h-64 flex items-center justify-center">
                <canvas
                  baseChart
                  [data]="attendanceChartData()"
                  [options]="doughnutChartOptions"
                  type="doughnut"
                ></canvas>
              </div>
            } @else {
              <p class="text-sm text-slate-500 py-12 text-center">Aguardando as primeiras inscrições.</p>
            }
          </div>
        </div>
      }

      <!-- Gestão de Lotes -->
      <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs mb-8">
        <div class="flex flex-wrap items-center justify-between gap-3 mb-5">
          <div>
            <h2 class="text-lg font-bold text-slate-900">Lotes de Ingressos</h2>
            <p class="text-xs text-slate-500">Controle de capacidade protegido por lock pessimista contra overbooking.</p>
          </div>
          <button
            type="button"
            (click)="openNewBatchForm()"
            class="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 cursor-pointer"
          >
            <lucide-icon [img]="PlusIcon" [size]="16" />
            Novo Lote
          </button>
        </div>

        @if (showBatchForm()) {
          <form
            [formGroup]="batchForm"
            (ngSubmit)="saveBatch()"
            class="mb-6 rounded-xl bg-slate-50 border border-slate-200 p-5 space-y-4"
          >
            <div class="flex items-center justify-between">
              <h3 class="text-sm font-bold text-slate-800">
                {{ editingBatchId() ? 'Editar Lote' : 'Adicionar Novo Lote' }}
              </h3>
              <button
                type="button"
                (click)="closeBatchForm()"
                class="rounded-lg p-1 text-slate-500 hover:bg-slate-200 cursor-pointer"
              >
                <lucide-icon [img]="XIcon" [size]="16" />
              </button>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Nome do lote *</label>
                <input
                  type="text"
                  formControlName="name"
                  placeholder="Ex.: 1º Lote"
                  class="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Capacidade máxima *</label>
                <input
                  type="number"
                  min="1"
                  formControlName="capacity"
                  class="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Preço (R$) *</label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  formControlName="priceReais"
                  class="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Início das vendas *</label>
                <input
                  type="datetime-local"
                  formControlName="startsAt"
                  class="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Término das vendas *</label>
                <input
                  type="datetime-local"
                  formControlName="endsAt"
                  class="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            <div class="flex justify-end gap-2">
              <button
                type="button"
                (click)="closeBatchForm()"
                class="rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 cursor-pointer"
              >
                Cancelar
              </button>
              <button
                type="submit"
                [disabled]="savingBatch()"
                class="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60 cursor-pointer"
              >
                {{ savingBatch() ? 'Salvando...' : editingBatchId() ? 'Atualizar Lote' : 'Criar Lote' }}
              </button>
            </div>
          </form>
        }

        @if (event()?.batches?.length) {
          <div class="overflow-x-auto">
            <table class="w-full text-left text-sm">
              <thead class="border-b border-slate-200 text-xs uppercase text-slate-500">
                <tr>
                  <th class="py-3 pr-4">Lote</th>
                  <th class="py-3 px-4">Preço</th>
                  <th class="py-3 px-4">Vendidos / Capacidade</th>
                  <th class="py-3 px-4">Período</th>
                  <th class="py-3 pl-4 text-right">Ações</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @for (batch of event()!.batches; track batch.id) {
                  <tr>
                    <td class="py-3 pr-4 font-semibold text-slate-900">
                      {{ batch.name }}
                      @if (batch.soldOut) {
                        <span class="ml-2 rounded-full bg-rose-100 px-2 py-0.5 text-[11px] font-semibold text-rose-700">
                          Esgotado
                        </span>
                      }
                    </td>
                    <td class="py-3 px-4 text-slate-700">{{ formatPrice(batch.priceCents) }}</td>
                    <td class="py-3 px-4 text-slate-700">
                      <strong>{{ batch.soldCount }}</strong> / {{ batch.capacity }}
                    </td>
                    <td class="py-3 px-4 text-xs text-slate-500">
                      {{ formatDate(batch.startsAt) }} — {{ formatDate(batch.endsAt) }}
                    </td>
                    <td class="py-3 pl-4 text-right">
                      <button
                        type="button"
                        (click)="editBatch(batch)"
                        class="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                      >
                        <lucide-icon [img]="EditIcon" [size]="14" />
                        Editar
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <p class="text-sm text-slate-500 bg-slate-50 rounded-xl p-4">Nenhum lote cadastrado neste evento.</p>
        }
      </div>

      <!-- Gestão de Equipe STAFF -->
      <div class="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs">
        <div class="flex items-center gap-2 mb-1">
          <lucide-icon [img]="ShieldIcon" [size]="20" class="text-indigo-600" />
          <h2 class="text-lg font-bold text-slate-900">Equipe de Portaria (STAFF)</h2>
        </div>
        <p class="text-xs text-slate-500 mb-5">
          Associe usuários com perfil STAFF pelo e-mail para liberar o leitor de QR Code deste evento.
        </p>

        <form [formGroup]="staffForm" (ngSubmit)="addStaff()" class="flex flex-col sm:flex-row gap-2.5 mb-5 max-w-xl">
          <input
            type="email"
            formControlName="email"
            placeholder="E-mail do usuário STAFF (ex.: porteiro@gately.app)"
            class="flex-1 rounded-xl border border-slate-300 px-4 py-2.5 text-sm outline-none focus:border-indigo-500"
          />
          <button
            type="submit"
            [disabled]="addingStaff()"
            class="inline-flex items-center justify-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-600 disabled:opacity-60 cursor-pointer"
          >
            <lucide-icon [img]="UserPlusIcon" [size]="16" />
            {{ addingStaff() ? 'Associando...' : 'Associar Staff' }}
          </button>
        </form>

        @if (staffList().length > 0) {
          <div class="divide-y divide-slate-100 border border-slate-200 rounded-xl">
            @for (member of staffList(); track member.userId) {
              <div class="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <p class="text-sm font-semibold text-slate-900">{{ member.name }}</p>
                  <p class="text-xs text-slate-500">{{ member.email }}</p>
                </div>
                <button
                  type="button"
                  (click)="removeStaff(member)"
                  class="inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium text-rose-600 hover:bg-rose-50 cursor-pointer"
                >
                  <lucide-icon [img]="TrashIcon" [size]="14" />
                  Remover
                </button>
              </div>
            }
          </div>
        } @else {
          <p class="text-sm text-slate-500 bg-slate-50 rounded-xl p-4">
            Nenhum membro de STAFF associado ainda. Você (organizador) também pode fazer check-in na tela de Portaria.
          </p>
        }
      </div>
    </div>
  `,
})
export class EventDashboardComponent implements OnInit {
  readonly id = input.required<string>();

  private readonly eventService = inject(EventService);
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  readonly ArrowLeftIcon = ArrowLeft;
  readonly RefreshIcon = RefreshCw;
  readonly EditIcon = Edit3;
  readonly GlobeIcon = Globe;
  readonly UsersIcon = Users;
  readonly CheckIcon = CheckCircle2;
  readonly PercentIcon = Percent;
  readonly TicketIcon = Ticket;
  readonly PlusIcon = Plus;
  readonly XIcon = X;
  readonly ShieldIcon = ShieldCheck;
  readonly UserPlusIcon = UserPlus;
  readonly TrashIcon = Trash2;

  readonly event = signal<EventResponse | null>(null);
  readonly metrics = signal<EventMetricsResponse | null>(null);
  readonly staffList = signal<StaffMemberResponse[]>([]);

  readonly showBatchForm = signal(false);
  readonly editingBatchId = signal<string | null>(null);
  readonly savingBatch = signal(false);
  readonly addingStaff = signal(false);

  formatDate = formatDateTimeBR;
  formatPrice = formatCurrencyBRL;

  readonly batchForm = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.minLength(2)]],
    capacity: [50, [Validators.required, Validators.min(1)]],
    priceReais: [0, [Validators.required, Validators.min(0)]],
    startsAt: ['', [Validators.required]],
    endsAt: ['', [Validators.required]],
  });

  readonly staffForm = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  readonly barChartOptions: ChartConfiguration<'bar'>['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { position: 'bottom' },
    },
    scales: {
      x: { stacked: true },
      y: { stacked: true, beginAtZero: true, ticks: { precision: 0 } },
    },
  };

  readonly doughnutChartOptions: ChartConfiguration<'doughnut'>['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { position: 'bottom' },
    },
  };

  readonly salesChartData = computed<ChartData<'bar'>>(() => {
    const batches = this.metrics()?.salesByBatch ?? [];
    return {
      labels: batches.map((b) => b.batchName),
      datasets: [
        {
          label: 'Vendidos',
          data: batches.map((b) => b.soldCount),
          backgroundColor: '#4f46e5',
          borderRadius: 6,
        },
        {
          label: 'Disponíveis',
          data: batches.map((b) => b.remainingSlots),
          backgroundColor: '#e2e8f0',
          borderRadius: 6,
        },
      ],
    };
  });

  readonly attendanceChartData = computed<ChartData<'doughnut'>>(() => {
    const m = this.metrics();
    const checkedIn = m?.totalCheckedIn ?? 0;
    const absent = Math.max(0, (m?.totalRegistrations ?? 0) - checkedIn);
    return {
      labels: ['Check-in confirmado', 'Ainda ausentes'],
      datasets: [
        {
          data: [checkedIn, absent],
          backgroundColor: ['#10b981', '#e2e8f0'],
          hoverOffset: 4,
        },
      ],
    };
  });

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    const eventId = this.id();
    this.eventService.getEventById(eventId).subscribe({
      next: (ev) => this.event.set(ev),
      error: (err) => this.toast.error('Erro ao carregar evento', this.auth.extractErrorMessage(err)),
    });
    this.eventService.getEventMetrics(eventId).subscribe({
      next: (m) => this.metrics.set(m),
      error: (err) => this.toast.error('Erro ao carregar métricas', this.auth.extractErrorMessage(err)),
    });
    this.eventService.listStaff(eventId).subscribe({
      next: (list) => this.staffList.set(list),
      error: () => {},
    });
  }

  publishEvent(): void {
    this.eventService.publishEvent(this.id()).subscribe({
      next: () => {
        this.toast.success('Evento publicado!', 'Agora participantes podem visualizar e se inscrever.');
        this.loadAll();
      },
      error: (err) => this.toast.error('Erro ao publicar', this.auth.extractErrorMessage(err)),
    });
  }

  openNewBatchForm(): void {
    this.editingBatchId.set(null);
    const now = new Date();
    const evEnds = this.event()?.startsAt ?? new Date(now.getTime() + 7 * 86400_000).toISOString();
    this.batchForm.reset({
      name: '',
      capacity: 50,
      priceReais: 0,
      startsAt: toDateTimeLocalInput(now.toISOString()),
      endsAt: toDateTimeLocalInput(evEnds),
    });
    this.showBatchForm.set(true);
  }

  editBatch(batch: BatchResponse): void {
    this.editingBatchId.set(batch.id);
    this.batchForm.setValue({
      name: batch.name,
      capacity: batch.capacity,
      priceReais: Number((batch.priceCents / 100).toFixed(2)),
      startsAt: toDateTimeLocalInput(batch.startsAt),
      endsAt: toDateTimeLocalInput(batch.endsAt),
    });
    this.showBatchForm.set(true);
  }

  closeBatchForm(): void {
    this.showBatchForm.set(false);
    this.editingBatchId.set(null);
  }

  saveBatch(): void {
    if (this.batchForm.invalid) {
      this.batchForm.markAllAsTouched();
      return;
    }

    const v = this.batchForm.getRawValue();
    if (new Date(v.endsAt) <= new Date(v.startsAt)) {
      this.toast.warning('Datas inválidas', 'O término das vendas do lote deve ser posterior ao início.');
      return;
    }

    this.savingBatch.set(true);
    const payload = {
      name: v.name.trim(),
      capacity: Number(v.capacity),
      priceCents: Math.round(Number(v.priceReais) * 100),
      startsAt: fromDateTimeLocalInput(v.startsAt),
      endsAt: fromDateTimeLocalInput(v.endsAt),
    };

    const batchId = this.editingBatchId();
    const req$ = batchId
      ? this.eventService.updateBatch(batchId, payload)
      : this.eventService.createBatch(this.id(), payload);

    req$.subscribe({
      next: () => {
        this.savingBatch.set(false);
        this.toast.success(batchId ? 'Lote atualizado!' : 'Lote criado com sucesso!');
        this.closeBatchForm();
        this.loadAll();
      },
      error: (err) => {
        this.savingBatch.set(false);
        this.toast.error('Erro ao salvar lote', this.auth.extractErrorMessage(err));
      },
    });
  }

  addStaff(): void {
    if (this.staffForm.invalid) {
      this.staffForm.markAllAsTouched();
      return;
    }

    this.addingStaff.set(true);
    const email = this.staffForm.controls.email.value.trim();
    this.eventService.addStaff(this.id(), email).subscribe({
      next: (member) => {
        this.addingStaff.set(false);
        this.staffForm.reset();
        this.toast.success('Staff associado!', `${member.name} agora pode operar a portaria deste evento.`);
        this.loadAll();
      },
      error: (err) => {
        this.addingStaff.set(false);
        this.toast.error('Não foi possível associar staff', this.auth.extractErrorMessage(err));
      },
    });
  }

  removeStaff(member: StaffMemberResponse): void {
    if (!confirm(`Remover ${member.name} da equipe de portaria?`)) return;
    this.eventService.removeStaff(this.id(), member.userId).subscribe({
      next: () => {
        this.toast.success('Staff removido do evento.');
        this.loadAll();
      },
      error: (err) => this.toast.error('Erro ao remover staff', this.auth.extractErrorMessage(err)),
    });
  }
}