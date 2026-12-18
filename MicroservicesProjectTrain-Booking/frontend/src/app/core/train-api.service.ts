import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Train, TrainListResponse } from './models';

const API = '/api';

@Injectable({ providedIn: 'root' })
export class TrainApiService {
  private readonly http = inject(HttpClient);
  getAll(): Observable<TrainListResponse | Train[] | null> {
    return this.http.get<TrainListResponse | Train[] | null>(API + '/trains/allTrains');
  }
  getAvailability(trainId: number): Observable<{ trainName: string; availableSeats: number; farePerSeat: number | null }> {
    return this.http.get<{ trainName: string; availableSeats: number; farePerSeat: number | null }>(
      API + '/trains/' + trainId + '/available-seats'
    );
  }
  add(train: Omit<Train, 'id'>): Observable<unknown> {
    return this.http.post(API + '/trains/add', train);
  }
  delete(trainId: number): Observable<unknown> {
    return this.http.delete(API + '/trains/deleteTrainById/' + trainId);
  }
  update(trainId: number, train: Omit<Train, 'id'>): Observable<unknown> {
    return this.http.put(API + '/trains/' + trainId, train);
  }
}
