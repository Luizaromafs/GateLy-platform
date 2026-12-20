import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  ApiErrorResponse,
  AuthResponse,
  LoginPayload,
  RegisterPayload,
  Role,
  UserSummary,
} from '../models/api.models';

const STORAGE_KEY = 'gately_auth_session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly sessionState = signal<AuthResponse | null>(this.loadStoredSession());

  readonly session = this.sessionState.asReadonly();
  readonly user = computed<UserSummary | null>(() => this.sessionState()?.user ?? null);
  readonly token = computed<string | null>(() => this.sessionState()?.token ?? null);
  readonly role = computed<Role | null>(() => this.sessionState()?.user.role ?? null);
  readonly isAuthenticated = computed<boolean>(() => this.sessionState() !== null);
  readonly isOrganizer = computed<boolean>(() => this.role() === 'ORGANIZER');
  readonly isParticipant = computed<boolean>(() => this.role() === 'PARTICIPANT');
  readonly isStaff = computed<boolean>(() => this.role() === 'STAFF');

  register(payload: RegisterPayload): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${environment.apiUrl}/auth/register`, payload)
      .pipe(tap((res) => this.persistSession(res)));
  }

  login(payload: LoginPayload): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${environment.apiUrl}/auth/login`, payload)
      .pipe(tap((res) => this.persistSession(res)));
  }

  logout(redirectToLogin = true): void {
    localStorage.removeItem(STORAGE_KEY);
    this.sessionState.set(null);
    if (redirectToLogin) {
      void this.router.navigate(['/login']);
    }
  }

  hasAnyRole(roles: Role[]): boolean {
    const current = this.role();
    return current !== null && roles.includes(current);
  }

  getHomeRouteForRole(role: Role | null = this.role()): string {
    switch (role) {
      case 'ORGANIZER':
        return '/organizer';
      case 'STAFF':
        return '/staff/checkin';
      default:
        return '/events';
    }
  }

  extractErrorMessage(err: unknown, fallback = 'Ocorreu um erro inesperado.'): string {
    if (err instanceof HttpErrorResponse) {
      const apiErr = err.error as Partial<ApiErrorResponse> | null;
      if (apiErr?.message) {
        return apiErr.details?.length
          ? `${apiErr.message} (${apiErr.details.join('; ')})`
          : apiErr.message;
      }
      if (err.status === 0) {
        return 'Não foi possível conectar ao servidor. Verifique se a API está ativa.';
      }
    }
    return fallback;
  }

  private persistSession(auth: AuthResponse): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(auth));
    this.sessionState.set(auth);
  }

  private loadStoredSession(): AuthResponse | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw) as AuthResponse;
      if (!parsed?.token || !parsed?.user?.role) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return parsed;
    } catch {
      localStorage.removeItem(STORAGE_KEY);
      return null;
    }
  }
}