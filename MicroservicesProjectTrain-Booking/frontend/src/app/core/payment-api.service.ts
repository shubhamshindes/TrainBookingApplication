import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Transaction } from './models';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class PaymentApiService {
  private readonly http = inject(HttpClient);
  get(bookingId: number): Observable<Transaction> {
    return this.http.get<Transaction>(API + '/payments/' + bookingId);
  }
  charge(bookingId: number, amount: number): Observable<Transaction> {
    return this.http.post<Transaction>(API + '/payments/charge', { bookingId, amount });
  }
  refund(bookingId: number): Observable<Transaction> {
    return this.http.post<Transaction>(API + '/payments/refund/' + bookingId, {});
  }
}
