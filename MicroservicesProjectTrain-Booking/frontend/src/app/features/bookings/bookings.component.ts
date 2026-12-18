import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { BookingApiService } from '../../core/booking-api.service';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';
import { PaymentApiService } from '../../core/payment-api.service';
import { ToastService } from '../../core/toast.service';
import { TrainApiService } from '../../core/train-api.service';
import { Booking, Train, TrainListResponse, Transaction } from '../../core/models';

const PAYMENT_STORAGE_KEY = 'trackline_transactions';

@Component({
  selector: 'rail-bookings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './bookings.component.html'
})
export class BookingsComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly bookingsApi = inject(BookingApiService);
  private readonly trainsApi = inject(TrainApiService);
  private readonly paymentsApi = inject(PaymentApiService);
  private readonly toast = inject(ToastService);
  bookings: Booking[] = [];
  trains: Train[] = [];
  transactions: Record<number, Transaction> = {};
  loading = false;
  cancellingId: number | null = null;
  statusFilter: 'ALL' | 'PAYMENT_PENDING' | 'PAID' | 'REFUNDED' = 'ALL';
  searchText = '';

  get filteredBookings(): Booking[] {
    const query = this.searchText.trim().toLocaleLowerCase();
    return this.bookings.filter((booking) => {
      const transaction = this.transactionFor(booking);
      const statusMatches =
        this.statusFilter === 'ALL'
        || (this.statusFilter === 'PAYMENT_PENDING' && !transaction)
        || (this.statusFilter === 'PAID' && transaction?.status === 'SUCCESS')
        || (this.statusFilter === 'REFUNDED' && transaction?.status === 'REFUNDED');
      const textMatches = !query
        || booking.trainName.toLocaleLowerCase().includes(query)
        || String(booking.trainId).includes(query)
        || String(booking.bookingId).includes(query);
      return statusMatches && textMatches;
    });
  }

  get pendingCount(): number {
    return this.bookings.filter((booking) => !this.transactionFor(booking)).length;
  }

  ngOnInit(): void {
    this.readTransactions();
    this.load();
  }

  load(): void {
    const user = this.auth.user();
    if (!user) {
      return;
    }
    this.loading = true;
    this.bookingsApi.getForUser(user.id).subscribe({
      next: (response) => {
        this.bookings = response?.bookings ?? [];
        this.loadTransactions();
        this.loading = false;
      },
      error: (error: unknown) => {
        this.loading = false;
        this.toast.error(apiError(error, 'Booking history could not be loaded.'));
      }
    });
    this.trainsApi.getAll().subscribe({
      next: (response) => this.trains = this.trainList(response),
      error: () => this.trains = []
    });
  }

  routeFor(booking: Booking): Train | undefined {
    return this.trains.find((train) => train.id === booking.trainId);
  }

  transactionFor(booking: Booking): Transaction | undefined {
    return this.transactions[booking.bookingId];
  }

  canPay(booking: Booking): boolean {
    return typeof booking.totalFare === 'number' && Number.isFinite(booking.totalFare) && booking.totalFare > 0;
  }

  processPayment(booking: Booking): void {
    const amount = booking.totalFare;
    if (!this.canPay(booking) || amount == null) {
      this.toast.error('This booking has no recorded fare.');
      return;
    }
    this.paymentsApi.charge(booking.bookingId, amount).subscribe({
      next: (transaction) => {
        this.transactions[booking.bookingId] = transaction;
        this.saveTransactions();
        this.toast.success('Sandbox payment recorded for booking #' + booking.bookingId + '.');
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'Payment could not be recorded.'))
    });
  }

  refund(booking: Booking): void {
    if (!window.confirm('Issue a refund for booking #' + booking.bookingId + '?')) {
      return;
    }
    this.paymentsApi.refund(booking.bookingId).subscribe({
      next: (transaction) => {
        this.transactions[booking.bookingId] = transaction;
        this.saveTransactions();
        this.toast.success('Refund recorded for booking #' + booking.bookingId + '.');
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'Refund could not be processed.'))
    });
  }

  cancel(booking: Booking): void {
    if (!window.confirm('Cancel reservation #' + booking.bookingId + '? The reserved seats will be restored.')) {
      return;
    }
    this.cancellingId = booking.bookingId;
    this.bookingsApi.cancel(booking.bookingId).subscribe({
      next: (response) => {
        this.cancellingId = null;
        delete this.transactions[booking.bookingId];
        this.saveTransactions();
        this.toast.success(response.message || 'Booking cancelled successfully.');
        this.load();
      },
      error: (error: unknown) => {
        this.cancellingId = null;
        this.toast.error(apiError(error, 'The booking could not be cancelled.'));
      }
    });
  }

  private trainList(response: TrainListResponse | Train[] | null): Train[] {
    return Array.isArray(response) ? response : response?.data ?? [];
  }

  private loadTransactions(): void {
    for (const booking of this.bookings) {
      this.paymentsApi.get(booking.bookingId).subscribe({
        next: (transaction) => {
          this.transactions[booking.bookingId] = transaction;
          this.saveTransactions();
        },
        error: () => {
          // A booking has no payment transaction until a payment is recorded.
        }
      });
    }
  }

  private readTransactions(): void {
    try {
      this.transactions = JSON.parse(localStorage.getItem(PAYMENT_STORAGE_KEY) ?? '{}') as Record<number, Transaction>;
    } catch {
      this.transactions = {};
    }
  }

  private saveTransactions(): void {
    localStorage.setItem(PAYMENT_STORAGE_KEY, JSON.stringify(this.transactions));
  }
}
