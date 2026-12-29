import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  AlertCircle,
  Eye,
  EyeOff,
  Lock,
  LogIn,
  LucideAngularModule,
  Mail,
  QrCode,
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LucideAngularModule],
  template: `
    <div class="min-h-[calc(100vh-8rem)] flex items-center justify-center px-4 py-12">
      <div class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-sm p-8">
        <div class="text-center mb-8">
          <div class="mx-auto h-12 w-12 rounded-2xl bg-indigo-600 text-white flex items-center justify-center shadow-sm mb-3">
            <lucide-icon [img]="QrCodeIcon" [size]="24" />
          </div>
          <h1 class="text-2xl font-bold text-slate-900">Entrar no Gately</h1>
          <p class="mt-1 text-sm text-slate-500">Acesse seus ingressos, eventos ou leitor de portaria</p>
        </div>

        @if (errorMessage()) {
          <div class="mb-5 flex items-start gap-2.5 rounded-xl bg-rose-50 border border-rose-200 p-3.5 text-sm text-rose-700">
            <lucide-icon [img]="AlertIcon" [size]="18" class="shrink-0 mt-0.5" />
            <span>{{ errorMessage() }}</span>
          </div>
        }

        <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4">
          <div>
            <label for="email" class="block text-sm font-medium text-slate-700 mb-1.5">E-mail</label>
            <div class="relative">
              <lucide-icon [img]="MailIcon" [size]="17" class="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
              <input
                id="email"
                type="email"
                formControlName="email"
                autocomplete="email"
                placeholder="voce@exemplo.com"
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
                [type]="showPassword() ? 'text' : 'password'"
                formControlName="password"
                autocomplete="current-password"
                placeholder="••••••••"
                class="w-full rounded-xl border border-slate-300 pl-10 pr-11 py-2.5 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 outline-none transition"
              />
              <button
                type="button"
                (click)="showPassword.set(!showPassword())"
                class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 cursor-pointer"
                [attr.aria-label]="showPassword() ? 'Ocultar senha' : 'Mostrar senha'"
              >
                <lucide-icon [img]="showPassword() ? EyeOffIcon : EyeIcon" [size]="17" />
              </button>
            </div>
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <p class="mt-1 text-xs text-rose-600">Informe sua senha.</p>
            }
          </div>

          <button
            type="submit"
            [disabled]="submitting()"
            class="w-full mt-2 inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60 transition cursor-pointer"
          >
            <lucide-icon [img]="LogInIcon" [size]="18" />
            {{ submitting() ? 'Entrando...' : 'Entrar' }}
          </button>
        </form>

        <p class="mt-6 text-center text-sm text-slate-600">
          Ainda não tem conta?
          <a routerLink="/register" class="font-semibold text-indigo-600 hover:text-indigo-700">Criar conta gratuita</a>
        </p>
      </div>
    </div>
  `,
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);

  readonly QrCodeIcon = QrCode;
  readonly MailIcon = Mail;
  readonly LockIcon = Lock;
  readonly LogInIcon = LogIn;
  readonly AlertIcon = AlertCircle;
  readonly EyeIcon = Eye;
  readonly EyeOffIcon = EyeOff;

  readonly submitting = signal(false);
  readonly showPassword = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.maxLength(72)]],
  });

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.auth.login(this.form.getRawValue()).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.toast.success(`Bem-vindo(a), ${res.user.name}!`);
        const safeRedirect = this.getSafeRedirect(this.route.snapshot.queryParamMap.get('redirect'));
        const target = safeRedirect ?? this.auth.getHomeRouteForRole(res.user.role);
        void this.router.navigateByUrl(target);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(this.auth.extractErrorMessage(err, 'E-mail ou senha inválidos.'));
      },
    });
  }

  private getSafeRedirect(raw: string | null): string | null {
    if (!raw) return null;
    if (!raw.startsWith('/') || raw.startsWith('//') || raw.startsWith('/\\')) {
      return null;
    }
    if (raw.includes('://') || /[\r\n\t]/.test(raw)) {
      return null;
    }
    if (raw.startsWith('/login') || raw.startsWith('/register')) {
      return null;
    }
    return raw;
  }
}
