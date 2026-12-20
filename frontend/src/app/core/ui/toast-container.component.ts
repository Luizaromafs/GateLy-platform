import { Component, inject } from '@angular/core';
import {
  AlertTriangle,
  CheckCircle2,
  Info,
  LucideAngularModule,
  X,
  XCircle,
} from 'lucide-angular';
import { ToastService, ToastType } from '../services/toast.service';

@Component({
  selector: 'app-toast-container',
  standalone: true,
  imports: [LucideAngularModule],
  template: `
    <div
      class="fixed top-4 right-4 z-50 flex flex-col gap-2.5 w-[calc(100vw-2rem)] max-w-sm pointer-events-none"
      aria-live="polite"
    >
      @for (toast of toastService.toasts(); track toast.id) {
        <div
          class="pointer-events-auto flex items-start gap-3 rounded-xl border p-4 shadow-lg backdrop-blur-sm transition-all"
          [class]="toastClasses(toast.type)"
        >
          <lucide-icon [img]="toastIcon(toast.type)" [size]="20" class="shrink-0 mt-0.5" />
          <div class="flex-1 min-w-0">
            <p class="text-sm font-semibold leading-tight">{{ toast.title }}</p>
            @if (toast.description) {
              <p class="mt-1 text-xs opacity-90 leading-relaxed">{{ toast.description }}</p>
            }
          </div>
          <button
            type="button"
            (click)="toastService.dismiss(toast.id)"
            class="shrink-0 rounded-md p-1 opacity-70 hover:opacity-100 transition cursor-pointer"
            aria-label="Fechar notificação"
          >
            <lucide-icon [img]="XIcon" [size]="16" />
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastContainerComponent {
  readonly toastService = inject(ToastService);
  readonly XIcon = X;

  toastIcon(type: ToastType) {
    switch (type) {
      case 'success':
        return CheckCircle2;
      case 'error':
        return XCircle;
      case 'warning':
        return AlertTriangle;
      default:
        return Info;
    }
  }

  toastClasses(type: ToastType): string {
    switch (type) {
      case 'success':
        return 'bg-emerald-50/95 border-emerald-200 text-emerald-900';
      case 'error':
        return 'bg-rose-50/95 border-rose-200 text-rose-900';
      case 'warning':
        return 'bg-amber-50/95 border-amber-200 text-amber-900';
      default:
        return 'bg-indigo-50/95 border-indigo-200 text-indigo-900';
    }
  }
}