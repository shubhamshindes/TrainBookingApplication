import { Injectable, computed, inject, signal } from '@angular/core';
import { catchError, map, Observable, of, shareReplay, switchMap, throwError } from 'rxjs';
import { User } from './models';
import { AuthApiService } from './auth-api.service';
import { UserApiService } from './user-api.service';

const TOKEN_KEY = 'trackline_token';
const USER_ID_KEY = 'trackline_user_id';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly authApi = inject(AuthApiService);
  private readonly usersApi = inject(UserApiService);
  readonly user = signal<User | null>(null);
  readonly isAdmin = computed(() => this.user()?.roles?.includes('ADMIN') ?? false);
  private sessionCheck: Observable<boolean> | null = null;
  private sessionGeneration = 0;

  requestLoginCode(userName: string, password: string, channel: 'EMAIL' | 'SMS'): Observable<{ requiresVerification: boolean; channel: 'EMAIL' | 'SMS'; message: string }> {
    return this.authApi.login(userName, password, channel);
  }

  verifyLoginCode(userName: string, code: string): Observable<User> {
    return this.authApi.verifyLoginCode(userName, code).pipe(
      map((rawToken) => rawToken.trim().replace(/^"|"$/g, '')),
      switchMap((token) => {
        if (!token) {
          return throwError(() => new Error('The login service returned an empty token.'));
        }
        this.sessionGeneration++;
        this.sessionCheck = null;
        localStorage.setItem(TOKEN_KEY, token);
        return this.usersApi.getMe().pipe(
          map((account) => {
            this.setUser(account);
            return account;
          }),
          catchError((error: unknown) => {
            this.clearSession();
            return throwError(() => error);
          })
        );
      })
    );
  }

  register(userName: string, email: string, phoneNumber: string, password: string): Observable<unknown> {
    return this.authApi.register(userName, email, phoneNumber, password);
  }

  requestPhoneVerificationCode(userName: string): Observable<{ message: string }> {
    return this.authApi.requestPhoneVerificationCode(userName);
  }

  verifyPhoneCode(userName: string, code: string): Observable<{ message: string }> {
    return this.authApi.verifyPhoneCode(userName, code);
  }

  requestEmailVerificationCode(userName: string): Observable<{ message: string }> {
    return this.authApi.requestEmailVerificationCode(userName);
  }

  verifyEmailCode(userName: string, code: string): Observable<{ message: string }> {
    return this.authApi.verifyEmailCode(userName, code);
  }

  requestPasswordResetCode(email: string, channel: 'EMAIL' | 'SMS'): Observable<{ message: string }> {
    return this.authApi.requestPasswordResetCode(email, channel);
  }

  completePasswordReset(email: string, code: string, newPassword: string): Observable<{ message: string }> {
    return this.authApi.completePasswordReset(email, code, newPassword);
  }

  ensureSession(): Observable<boolean> {
    if (this.user()) {
      return of(true);
    }
    if (this.sessionCheck) {
      return this.sessionCheck;
    }
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) {
      return of(false);
    }
    const generation = this.sessionGeneration;
    this.sessionCheck = this.usersApi.getMe().pipe(
      map((account) => {
        if (generation !== this.sessionGeneration || localStorage.getItem(TOKEN_KEY) !== token) {
          return false;
        }
        if (!account?.id) {
          this.clearSession();
          return false;
        }
        this.setUser(account);
        return true;
      }),
      catchError(() => {
        if (generation === this.sessionGeneration && localStorage.getItem(TOKEN_KEY) === token) {
          this.clearSession();
        }
        return of(false);
      }),
      shareReplay({ bufferSize: 1, refCount: false })
    );
    return this.sessionCheck;
  }

  updateCurrentUser(user: User): void {
    this.setUser(user);
  }

  logout(): void {
    this.clearSession();
  }

  private setUser(user: User): void {
    this.user.set(user);
    localStorage.setItem(USER_ID_KEY, String(user.id));
    this.sessionCheck = of(true);
  }

  private clearSession(): void {
    this.sessionGeneration++;
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_ID_KEY);
    this.user.set(null);
    this.sessionCheck = null;
  }

  private usernameFromToken(token: string): string {
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      const paddedPayload = payload.padEnd(Math.ceil(payload.length / 4) * 4, '=');
      const claims = JSON.parse(atob(paddedPayload)) as Record<string, unknown>;
      const username = claims['sub'] ?? claims['username'];
      return typeof username === 'string' ? username : '';
    } catch {
      return '';
    }
  }
}
