import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, catchError, of, tap } from 'rxjs';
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
  readonly user = computed<UserSummary | null>(() => {
    const current = this.sessionState();
    if (!current || this.isTokenExpired(current.token)) return null;
    return current.user;
  });
  readonly token = computed<string | null>(() => {
    const current = this.sessionState();
    if (!current || this.isTokenExpired(current.token)) return null;
    return current.token;
  });
  readonly role = computed<Role | null>(() => this.user()?.role ?? null);
  readonly isAuthenticated = computed<boolean>(() => this.token() !== null);
  readonly isOrganizer = computed<boolean>(() => this.role() === 'ORGANIZER');
  readonly isParticipant = computed<boolean>(() => this.role() === 'PARTICIPANT');
  readonly isStaff = computed<boolean>(() => this.role() === 'STAFF');

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', (event: StorageEvent) => {
        if (event.key === STORAGE_KEY) {
          this.sessionState.set(this.loadStoredSession());
        }
      });
    }
  }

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

  changePassword(currentPassword: string, newPassword: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${environment.apiUrl}/auth/change-password`, {
        currentPassword,
        newPassword,
      })
      .pipe(tap((res) => this.persistSession(res)));
  }

  logout(redirectToLogin = true, notifyBackend = true): void {
    const activeToken = this.token();
    if (notifyBackend && activeToken) {
      const headers = new HttpHeaders({ Authorization: `Bearer ${activeToken}` });
      this.http
        .post(`${environment.apiUrl}/auth/logout`, {}, { headers })
        .pipe(catchError(() => of(null)))
        .subscribe();
    }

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

  isTokenExpired(token: string): boolean {
    const parts = token.split('.');
    if (parts.length !== 3) return true;

    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
      const payload = JSON.parse(atob(padded)) as { exp?: unknown };
      if (typeof payload.exp !== 'number') return true;
      return Date.now() >= payload.exp * 1000;
    } catch {
      return true;
    }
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
      if (!parsed?.token || !parsed?.user?.role || this.isTokenExpired(parsed.token)) {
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
