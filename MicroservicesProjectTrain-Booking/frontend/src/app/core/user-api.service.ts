import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { User } from './models';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);
  getMe(): Observable<User> {
    return this.http.get<User>(API + '/user/me');
  }
  getAll(): Observable<User[] | null> {
    return this.http.get<User[] | null>(API + '/user/getAllUsers');
  }
  update(userId: number, updates: Partial<User>): Observable<unknown> {
    // The user-service returns a plain-text success message for updates.
    // Ask HttpClient for text so a successful HTTP 200 is not treated as a JSON parse error.
    return this.http.put(API + '/user/update/' + userId, updates, { responseType: 'text' });
  }
  delete(userId: number): Observable<unknown> {
    // deleteUserById also returns a plain-text success message.
    return this.http.delete(API + '/user/deleteUserById/' + userId, { responseType: 'text' });
  }
  changePassword(currentPassword: string, newPassword: string): Observable<unknown> {
    return this.http.put(API + '/user/change-password', { currentPassword, newPassword });
  }
}
