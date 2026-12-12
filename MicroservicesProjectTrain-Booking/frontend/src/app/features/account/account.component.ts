import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';
import { ToastService } from '../../core/toast.service';
import { UserApiService } from '../../core/user-api.service';
import { User } from '../../core/models';

@Component({
  selector: 'rail-account',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './account.component.html'
})
export class AccountComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly usersApi = inject(UserApiService);
  private readonly toast = inject(ToastService);
  profile = { userName: '', email: '' };
  busy = false;
  passwordBusy = false;
  passwordForm = { currentPassword: '', newPassword: '', confirmPassword: '' };
  passwordError = '';

  changePassword(): void {
    this.passwordError = '';
    if (this.passwordForm.newPassword.length < 8) {
      this.passwordError = 'Your new password must be at least 8 characters.';
      return;
    }
    if (this.passwordForm.newPassword !== this.passwordForm.confirmPassword) {
      this.passwordError = 'The new passwords do not match.';
      return;
    }
    this.passwordBusy = true;
    this.usersApi.changePassword(this.passwordForm.currentPassword, this.passwordForm.newPassword).subscribe({
      next: () => {
        this.passwordBusy = false;
        this.passwordForm = { currentPassword: '', newPassword: '', confirmPassword: '' };
        this.toast.success('Your password has been updated.');
      },
      error: (error: unknown) => {
        this.passwordBusy = false;
        this.passwordError = apiError(error, 'Your password could not be updated.');
      }
    });
  }

  ngOnInit(): void {
    const user = this.auth.user();
    this.profile = { userName: user?.userName ?? '', email: user?.email ?? '' };
  }

  save(): void {
    const user = this.auth.user();
    if (!user) {
      return;
    }
    this.busy = true;
    const updates = { userName: this.profile.userName.trim(), email: this.profile.email.trim() };
    this.usersApi.update(user.id, updates).subscribe({
      next: () => {
        const updated: User = { ...user, ...updates };
        this.auth.updateCurrentUser(updated);
        this.busy = false;
        this.toast.success('Your profile has been updated.');
      },
      error: (error: unknown) => {
        this.busy = false;
        this.toast.error(apiError(error, 'Your profile could not be updated.'));
      }
    });
  }
}
