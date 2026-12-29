import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ToastService } from '../services/toast.service';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const toast = inject(ToastService);
  const router = inject(Router);

  const token = authService.token();
  const isApiRequest = req.url.startsWith(environment.apiUrl);

  const authReq =
    token && isApiRequest
      ? req.clone({
          setHeaders: {
            Authorization: `Bearer ${token}`,
          },
        })
      : req;

  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && isApiRequest) {
        const isAuthEndpoint =
          req.url.includes('/auth/login') ||
          req.url.includes('/auth/register') ||
          req.url.includes('/auth/logout');

        if (error.status === 401 && !isAuthEndpoint) {
          authService.logout(false, false);
          toast.warning('Sessão expirada', 'Faça login novamente para continuar.');
          void router.navigate(['/login'], {
            queryParams: { redirect: router.url },
          });
        } else if (error.status === 403) {
          const message =
            error.error?.message ||
            'Você não tem permissão para acessar ou executar esta ação.';
          toast.error('Acesso negado', message);
        } else if (error.status === 429) {
          const message =
            error.error?.message ||
            'Aguarde alguns segundos antes de tentar novamente.';
          toast.warning('Muitas tentativas', message);
        }
      }

      return throwError(() => error);
    })
  );
};