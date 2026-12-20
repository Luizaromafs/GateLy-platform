import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import {
  AlertCircle,
  Briefcase,
  Lock,
  LucideAngularModule,
  Mail,
  QrCode,
  ScanLine,
  User,
  UserPlus,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { Role } from '../../core/models/api.models';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LucideAngularModule],
  template: `
    <div class="min-h-[calc(100vh-8rem)] flex items-center justify-center px-4 py-10">
      <div class="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-sm p-8">
        <div class="text-center mb-7">
          <div class="mx-auto h-12 w-12 rounded-2xl bg-indigo-600 text-white flex items-center justify-center shadow-sm mb-3">
            <lucide-icon [img]="QrCodeIcon" [size]="24" />
          </div>
          <h1 class="text-2xl font-bold text-slate-900">Criar conta no Gately</h1>
          <p class="mt-1 text-sm text-slate-500">Escolha seu perfil para começar agora mesmo</p>
        </div>

        @if (errorMessage()) {
          <div class="mb-5 flex items-start gap-2.5 rounded-xl bg-rose-50 border border-rose-200 p-3.5 text-sm text-rose-700">
            <lucide-icon [img]="AlertIcon" [size]="18" class="shrink-0 mt-0.5" />
            <span>{{ errorMessage() }}</span>
          </div>
        }

        <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4">
          <div>
            <label class="block text-sm font-medium text-slate-700 mb-2">Selecione seu perfil</label>
            <div class="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              @for (option of roleOptions; track option.value) {
                <button
                  type="button"
                  (click)="selectRole(option.value)"
                  class="flex flex-col items-center text-center rounded-xl border p-3 transition cursor-pointer"
                  [class]="
                    form.controls.role.value === option.value
                      ? 'border-indigo-600 bg-indigo-50 text-indigo-800 ring-2 ring-indigo-200'
                      : 'border-slate-200 hover:border-slate-300 text-slate-700'
                  "
                >
                  <lucide-icon [img]="option.icon" [size]="20" class="mb-1.5" />
                  <span class="text-xs font-semibold">{{ option.label }}</span>
                  <span class="text-[11px] opacity-75 mt-0.5">{{ option.hint }}</span>
                </button>
              }
            </div>
          </div>

          <div>
            <label for="name" class="block text-sm font-medium text-slate-700 mb-1.5">Nome completo</label>
            <div class="relative">
              <lucide-icon [img]="UserIcon" [size]="17" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                id="name"
                type="text"
                formControlName="name"
                placeholder="Ana Silva"
                class="w-full rounded-xl border border-slate-300 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none transition"
              />
            </div>
            @if (form.controls.name.touched && form.controls.name.invalid) {
              <p class="mt-1 text-xs text-rose-600">Informe seu nome (mínimo 2 caracteres).</p>
            }
          </div>

          <div>
            <label for="email" class="block text-sm font-medium text-slate-700 mb-1.5">E-mail</label>
            <div class="relative">
              <lucide-icon [img]="MailIcon" [size]="17" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                id="email"
                type="email"
                formControlName="email"
                placeholder="ana@exemplo.com"
                class="w-full rounded-xl border border-slate-300 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none transition"
              />
            </div>
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <p class="mt-1 text-xs text-rose-600">Informe um endereço de e-mail válido.</p>
            }
          </div>

          <div>
            <label for="password" class="block text-sm font-medium text-slate-700 mb-1.5">Senha</label>
            <div class="relative">
              <lucide-icon [img]="LockIcon" [size]="17" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                id="password"
                type="password"
                formControlName="password"
                placeholder="Mínimo 6 caracteres"
                class="w-full rounded-xl border border-slate-300 pl-10 pr-4 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none transition"
              />
            </div>
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <p class="mt-1 text-xs text-rose-600">A senha deve ter no mínimo 6 caracteres.</p>
            }
          </div>

          <button
            type="submit"
            [disabled]="submitting()"
            class="w-full mt-2 inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60 transition cursor-pointer"
          >
            <lucide-icon [img]="UserPlusIcon" [size]="18" />
            {{ submitting() ? 'Criando conta...' : 'Criar conta' }}
          </button>
        </form>

        <p class="mt-6 text-center text-sm text-slate-600">
          Já possui conta?
          <a routerLink="/login" class="font-semibold text-indigo-600 hover:text-indigo-700">Fazer login</a>
        </p>
      </div>
    </div>
  `,
})
export class RegisterComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly QrCodeIcon = QrCode;
  readonly UserIcon = User;
  readonly MailIcon = Mail;
  readonly LockIcon = Lock;
  readonly UserPlusIcon = UserPlus;
  readonly AlertIcon = AlertCircle;

  readonly roleOptions: { value: Role; label: string; hint: string; icon: typeof User }[] = [
    { value: 'PARTICIPANT', label: 'Participante', hint: 'Inscrever-se e baixar QR', icon: User },
    { value: 'ORGANIZER', label: 'Organizador', hint: 'Criar eventos e lotes', icon: Briefcase },
    { value: 'STAFF', label: 'Portaria (Staff)', hint: 'Ler QR Code na entrada', icon: ScanLine },
  ];

  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(150)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
    role: ['PARTICIPANT' as Role, [Validators.required]],
  });

  selectRole(role: Role): void {
    this.form.controls.role.setValue(role);
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.auth.register(this.form.getRawValue()).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.toast.success('Conta criada com sucesso!', `Bem-vindo(a) ao Gately, ${res.user.name}.`);
        void this.router.navigateByUrl(this.auth.getHomeRouteForRole(res.user.role));
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(this.auth.extractErrorMessage(err, 'Não foi possível criar a conta.'));
      },
    });
  }
}