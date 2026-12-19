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
  profile = { userName: '', email: '', phoneNumber: '' };
  busy = false;
  passwordBusy = false;
  phoneVerificationBusy = false;
  phoneCodeSent = false;
  phoneVerificationCode = '';
  phoneVerificationError = '';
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
    this.profile = {
      userName: user?.userName ?? '',
      email: user?.email ?? '',
      phoneNumber: user?.phoneNumber ?? ''
    };
  }

  save(): void {
    const user = this.auth.user();
    if (!user) {
      return;
    }
    this.busy = true;
    const updates = {
      userName: this.profile.userName.trim(),
      email: this.profile.email.trim(),
      phoneNumber: this.profile.phoneNumber.trim() || null
    };
    this.usersApi.update(user.id, updates).subscribe({
      next: () => {
        const phoneChanged = updates.phoneNumber !== (user.phoneNumber ?? null);
        const updated: User = {
          ...user,
          ...updates,
          phoneVerified: phoneChanged ? false : user.phoneVerified
        };
        this.auth.updateCurrentUser(updated);
        if (phoneChanged) {
          this.phoneCodeSent = false;
          this.phoneVerificationCode = '';
          this.phoneVerificationError = '';
        }
        this.busy = false;
        this.toast.success('Your profile has been updated.');
      },
      error: (error: unknown) => {
        this.busy = false;
        this.toast.error(apiError(error, 'Your profile could not be updated.'));
      }
    });
  }

  requestPhoneVerification(): void {
    const user = this.auth.user();
    if (!user || !user.phoneNumber) {
      return;
    }
    this.phoneVerificationError = '';
    this.phoneVerificationBusy = true;
    this.auth.requestPhoneVerificationCode(user.userName).subscribe({
      next: () => {
        this.phoneVerificationBusy = false;
        this.phoneCodeSent = true;
      },
      error: (error: unknown) => {
        this.phoneVerificationBusy = false;
        this.phoneVerificationError = apiError(error, 'We could not send the SMS code. Try again later.');
      }
    });
  }

  verifyPhone(): void {
    const user = this.auth.user();
    if (!user) {
      return;
    }
    this.phoneVerificationError = '';
    if (!/^\d{6}$/.test(this.phoneVerificationCode)) {
      this.phoneVerificationError = 'Enter the six-digit SMS code.';
      return;
    }
    this.phoneVerificationBusy = true;
    this.auth.verifyPhoneCode(user.userName, this.phoneVerificationCode).subscribe({
      next: () => {
        this.phoneVerificationBusy = false;
        this.phoneCodeSent = false;
        this.phoneVerificationCode = '';
        this.auth.updateCurrentUser({ ...user, phoneVerified: true });
        this.toast.success('Your mobile number has been verified.');
      },
      error: (error: unknown) => {
        this.phoneVerificationBusy = false;
        this.phoneVerificationError = apiError(error, 'The SMS code could not be verified.');
      }
    });
  }
}
