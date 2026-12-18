import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { BookingListResponse } from './models';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class BookingApiService {
  private readonly http = inject(HttpClient);
  create(userId: number, trainId: number, seatsBooked: number): Observable<{
    message: string;
    bookingId: number;
    farePerSeat: number;
    totalFare: number;
  }> {
    return this.http.post<{
      message: string;
      bookingId: number;
      farePerSeat: number;
      totalFare: number;
    }>(API + '/bookings/book', { userId, trainId, seatsBooked });
  }
  getForUser(userId: number): Observable<BookingListResponse> {
    return this.http.get<BookingListResponse>(API + '/bookings/user/' + userId);
  }
  cancelForTrain(trainId: number): Observable<unknown> {
    return this.http.delete(API + '/bookings/delete/train/' + trainId);
  }
  cancel(bookingId: number): Observable<{ message: string }> {
    return this.http.delete<{ message: string }>(API + '/bookings/' + bookingId);
  }
}
