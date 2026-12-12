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
  resetPassword(email: string, newPassword: string): Observable<unknown> {
    return this.http.post(API + '/public/forgot-password', { email, newPassword });
  }
}
