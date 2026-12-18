import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  private readonly http = inject(HttpClient);
  login(userName: string, password: string): Observable<string> {
    return this.http.post(API + '/public/login', { userName, password }, { responseType: 'text' });
  }
  register(userName: string, email: string, password: string): Observable<unknown> {
    return this.http.post(API + '/public/signup', { userName, email, password });
  }
  getAdminBootstrapStatus(): Observable<{ available: boolean }> {
    return this.http.get<{ available: boolean }>(API + '/public/admin-bootstrap/status');
  }
  bootstrapFirstAdmin(userName: string, email: string, password: string, bootstrapToken: string): Observable<unknown> {
    return this.http.post(API + '/public/admin-bootstrap', { userName, email, password, bootstrapToken });
  }
  requestPasswordResetCode(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/password-reset/request', { email });
  }
  completePasswordReset(email: string, code: string, newPassword: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(API + '/public/password-reset/complete', { email, code, newPassword });
  }
}
