import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BookingApiService } from '../../core/booking-api.service';
import { apiError } from '../../core/api-error';
import { ToastService } from '../../core/toast.service';
import { TrainApiService } from '../../core/train-api.service';
import { Train, TrainListResponse } from '../../core/models';

@Component({
  selector: 'rail-train-management',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './train-management.component.html'
})
export class TrainManagementComponent implements OnInit {
  private readonly trainsApi = inject(TrainApiService);
  private readonly bookingsApi = inject(BookingApiService);
  private readonly toast = inject(ToastService);
  trains: Train[] = [];
  newTrain = { name: '', source: '', destination: '', availableSeats: 100, farePerSeat: 0 };
  saving = false;
  editingId: number | null = null;

  beginEdit(train: Train): void {
    this.editingId = train.id;
  }

  cancelEdit(): void {
    this.editingId = null;
  }

  saveTrain(train: Train): void {
    const updates = {
      name: train.name.trim(),
      source: train.source.trim(),
      destination: train.destination.trim(),
      availableSeats: Math.max(0, Math.floor(Number(train.availableSeats))),
      farePerSeat: Number(train.farePerSeat)
    };
    if (!updates.name || !updates.source || !updates.destination || !Number.isFinite(updates.farePerSeat) || updates.farePerSeat <= 0) {
      this.toast.error('Train name, route stations, and a fare greater than zero are required.');
      return;
    }
    this.trainsApi.update(train.id, updates).subscribe({
      next: () => {
        this.editingId = null;
        this.toast.success(train.name + ' has been updated.');
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'The train could not be updated.'))
    });
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.trainsApi.getAll().subscribe({
      next: (response) => this.trains = this.trainList(response),
      error: (error: unknown) => this.toast.error(apiError(error, 'Train list could not be loaded.'))
    });
  }

  addTrain(): void {
    const train = {
      name: this.newTrain.name.trim(),
      source: this.newTrain.source.trim(),
      destination: this.newTrain.destination.trim(),
      availableSeats: Math.floor(Number(this.newTrain.availableSeats)),
      farePerSeat: Number(this.newTrain.farePerSeat)
    };
    if (!train.name || !train.source || !train.destination || train.availableSeats < 0
        || !Number.isFinite(train.farePerSeat) || train.farePerSeat <= 0) {
      this.toast.error('Complete every field with a valid seat count and per-seat fare.');
      return;
    }
    this.saving = true;
    this.trainsApi.add(train).subscribe({
      next: () => {
        this.saving = false;
        this.newTrain = { name: '', source: '', destination: '', availableSeats: 100, farePerSeat: 0 };
        this.toast.success('Train added to the network.');
        this.load();
      },
      error: (error: unknown) => {
        this.saving = false;
        this.toast.error(apiError(error, 'The train could not be added.'));
      }
    });
  }

  cancelBookings(train: Train): void {
    if (!window.confirm('Cancel every booking on ' + train.name + '? This restores the reserved seats.')) {
      return;
    }
    this.bookingsApi.cancelForTrain(train.id).subscribe({
      next: () => {
        this.toast.success('Bookings for ' + train.name + ' were cancelled and seats restored.');
        this.load();
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'Bookings could not be cancelled.'))
    });
  }

  removeTrain(train: Train): void {
    if (!window.confirm('Remove ' + train.name + '? Its bookings will be cancelled first.')) {
      return;
    }
    this.bookingsApi.cancelForTrain(train.id).subscribe({
      next: () => this.deleteTrainRecord(train),
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.deleteTrainRecord(train);
        } else {
          this.toast.error(apiError(error, 'Existing bookings could not be cancelled.'));
        }
      }
    });
  }

  private deleteTrainRecord(train: Train): void {
    this.trainsApi.delete(train.id).subscribe({
      next: () => {
        this.trains = this.trains.filter((item) => item.id !== train.id);
        this.toast.success(train.name + ' has been removed.');
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'The train could not be deleted.'))
    });
  }

  private trainList(response: TrainListResponse | Train[] | null): Train[] {
    return Array.isArray(response) ? response : response?.data ?? [];
  }
}
