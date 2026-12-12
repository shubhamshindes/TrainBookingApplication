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
    return this.http.put(API + '/user/update/' + userId, updates);
  }
  delete(userId: number): Observable<unknown> {
    return this.http.delete(API + '/user/deleteUserById/' + userId);
  }
  changePassword(currentPassword: string, newPassword: string): Observable<unknown> {
    return this.http.put(API + '/user/change-password', { currentPassword, newPassword });
  }
}
