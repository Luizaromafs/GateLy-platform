import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from '../models/api.models';
import { ToastService } from '../services/toast.service';
import { AuthService } from './auth.service';

export function roleGuard(allowedRoles: Role[]): CanActivateFn {
  return (_route, state) => {
    const authService = inject(AuthService);
    const router = inject(Router);
    const toast = inject(ToastService);

    if (!authService.isAuthenticated()) {
      toast.info('Login obrigatório', 'Entre com sua conta para acessar esta página.');
      return router.createUrlTree(['/login'], {
        queryParams: { redirect: state.url },
      });
    }

    if (!authService.hasAnyRole(allowedRoles)) {
      toast.error('Acesso negado', 'Seu perfil não possui permissão para acessar esta área.');
      return router.createUrlTree([authService.getHomeRouteForRole()]);
    }

    return true;
  };
}