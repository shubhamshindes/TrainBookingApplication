import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { TrainApiService } from '../../core/train-api.service';
import { BookingApiService } from '../../core/booking-api.service';
import { Train, TrainListResponse } from '../../core/models';

@Component({
  selector: 'rail-home',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './home.component.html'
})
export class HomeComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly trainsApi = inject(TrainApiService);
  private readonly bookingsApi = inject(BookingApiService);
  trains: Train[] = [];
  bookingCount = 0;

  ngOnInit(): void {
    const user = this.auth.user();
    if (!user) {
      return;
    }
    this.trainsApi.getAll().subscribe({
      next: (response) => {
        this.trains = Array.isArray(response) ? response : (response as TrainListResponse | null)?.data ?? [];
      },
      error: () => this.trains = []
    });
    this.bookingsApi.getForUser(user.id).subscribe({
      next: (response) => this.bookingCount = response?.bookings?.length ?? 0,
      error: () => this.bookingCount = 0
    });
  }
}
