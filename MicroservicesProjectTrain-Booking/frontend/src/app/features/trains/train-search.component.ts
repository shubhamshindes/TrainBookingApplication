import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { BookingApiService } from '../../core/booking-api.service';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';
import { ToastService } from '../../core/toast.service';
import { TrainApiService } from '../../core/train-api.service';
import { Train, TrainListResponse } from '../../core/models';

@Component({
  selector: 'rail-train-search',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './train-search.component.html'
})
export class TrainSearchComponent implements OnInit {
  private readonly trainsApi = inject(TrainApiService);
  private readonly bookingApi = inject(BookingApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  trains: Train[] = [];
  source = '';
  destination = '';
  seatCounts: Record<number, number> = {};
  loading = false;
  busyTrainId: number | null = null;
  sortBy: 'AVAILABILITY' | 'NAME' | 'ROUTE' | 'FARE' = 'AVAILABILITY';

  get sortedResults(): Train[] {
    return [...this.results].sort((a, b) => {
      if (this.sortBy === 'NAME') return a.name.localeCompare(b.name);
      if (this.sortBy === 'ROUTE') {
        return (a.source + a.destination).localeCompare(b.source + b.destination);
      }
      if (this.sortBy === 'FARE') {
        return (a.farePerSeat ?? Number.POSITIVE_INFINITY) - (b.farePerSeat ?? Number.POSITIVE_INFINITY);
      }
      return b.availableSeats - a.availableSeats;
    });
  }

  ngOnInit(): void {
    this.loadTrains();
  }

  get results(): Train[] {
    const from = this.source.trim().toLocaleLowerCase();
    const to = this.destination.trim().toLocaleLowerCase();
    return this.trains.filter((train) =>
      (!from || train.source.toLocaleLowerCase().includes(from)) &&
      (!to || train.destination.toLocaleLowerCase().includes(to))
    );
  }

  get sources(): string[] {
    return [...new Set(this.trains.map((train) => train.source))].sort();
  }

  get destinations(): string[] {
    return [...new Set(this.trains.map((train) => train.destination))].sort();
  }

  seatsFor(train: Train): number {
    return this.seatCounts[train.id] ?? 1;
  }

  totalFareFor(train: Train): number | null {
    if (train.farePerSeat == null || !Number.isFinite(train.farePerSeat) || train.farePerSeat <= 0) {
      return null;
    }
    const seats = Math.floor(Number(this.seatsFor(train)));
    if (!Number.isFinite(seats) || seats < 1) {
      return null;
    }
    return Math.round(train.farePerSeat * seats * 100) / 100;
  }

  search(): void {
    this.loadTrains();
  }

  clearSearch(): void {
    this.source = '';
    this.destination = '';
    this.loadTrains();
  }

  swapRoute(): void {
    const previousSource = this.source;
    this.source = this.destination;
    this.destination = previousSource;
  }

  refreshAvailability(train: Train): void {
    this.trainsApi.getAvailability(train.id).subscribe({
      next: ({ availableSeats, farePerSeat }) => {
        this.trains = this.trains.map((item) => item.id === train.id
          ? { ...item, availableSeats, farePerSeat }
          : item);
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'Availability could not be refreshed.'))
    });
  }

  book(train: Train): void {
    const user = this.auth.user();
    const seats = Math.floor(Number(this.seatsFor(train)));
    if (!user) {
      this.toast.error('Sign in again to reserve seats.');
      return;
    }
    if (seats < 1 || seats > train.availableSeats) {
      this.toast.error('Choose a seat count within the available seats.');
      return;
    }
    if (this.totalFareFor(train) == null) {
      this.toast.error('A fare has not been configured for this train yet.');
      return;
    }
    this.busyTrainId = train.id;
    this.bookingApi.create(user.id, train.id, seats).subscribe({
      next: (response) => {
        this.busyTrainId = null;
        this.toast.success((response?.message || 'Your seats are reserved.')
          + ' Total fare: ₹' + Number(response?.totalFare).toFixed(2) + '.');
        this.loadTrains();
      },
      error: (error: unknown) => {
        this.busyTrainId = null;
        this.toast.error(apiError(error, 'We could not complete this booking.'));
      }
    });
  }

  private loadTrains(): void {
    this.loading = true;
    this.trainsApi.getAll().subscribe({
      next: (response) => {
        this.trains = Array.isArray(response) ? response : (response as TrainListResponse | null)?.data ?? [];
        this.loading = false;
      },
      error: (error: unknown) => {
        this.loading = false;
        this.toast.error(apiError(error, 'Train service is unavailable. Check that the backend is running.'));
      }
    });
  }
}
