import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  private readonly http = inject(HttpClient);
  login(userName: string, password: string, channel: 'EMAIL' | 'SMS'): Observable<{ requiresVerification: boolean; channel: 'EMAIL' | 'SMS'; message: string }> {
    return this.http.post<{ requiresVerification: boolean; channel: 'EMAIL' | 'SMS'; message: string }>(
      API + '/public/login', { userName, password, channel }
    );
  }
  verifyLoginCode(userName: string, code: string): Observable<string> {
    return this.http.post(API + '/public/login/verify', { userName, code }, { responseType: 'text' });
  }
  register(userName: string, email: string, phoneNumber: string, password: string): Observable<unknown> {
    return this.http.post(API + '/public/signup', { userName, email, phoneNumber, password });
  }
  requestPhoneVerificationCode(userName: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/phone-verification/request', { userName });
  }
  verifyPhoneCode(userName: string, code: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/phone-verification/verify', { userName, code });
  }
  requestEmailVerificationCode(userName: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/email-verification/request', { userName });
  }
  verifyEmailCode(userName: string, code: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/email-verification/verify', { userName, code });
  }
  getAdminBootstrapStatus(): Observable<{ available: boolean }> {
    return this.http.get<{ available: boolean }>(API + '/public/admin-bootstrap/status');
  }
  bootstrapFirstAdmin(userName: string, email: string, password: string, bootstrapToken: string): Observable<unknown> {
    return this.http.post(API + '/public/admin-bootstrap', { userName, email, password, bootstrapToken });
  }
  requestPasswordResetCode(email: string, channel: 'EMAIL' | 'SMS'): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/password-reset/request', { email, channel });
  }
  completePasswordReset(email: string, code: string, newPassword: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/password-reset/complete', { email, code, newPassword });
  }
}
