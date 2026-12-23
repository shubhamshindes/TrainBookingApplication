import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { ToastService } from '../../core/toast.service';
import { apiError } from '../../core/api-error';

@Component({
  selector: 'rail-forgot-password',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './forgot-password.component.html'
})
export class ForgotPasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  email = '';
  channel: 'EMAIL' | 'SMS' = 'EMAIL';
  code = '';
  newPassword = '';
  confirmPassword = '';
  codeSent = false;
  busy = false;
  error = '';
  notice = '';

  requestCode(): void {
    this.error = '';
    this.notice = '';
    this.busy = true;
    this.auth.requestPasswordResetCode(this.email.trim(), this.channel).subscribe({
      next: ({ message }) => {
        this.busy = false;
        this.codeSent = true;
        this.notice = message;
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'We could not send a verification code. Try again later.');
      }
    });
  }

  submit(): void {
    this.error = '';
    this.notice = '';
    if (!/^\d{6}$/.test(this.code)) {
      this.error = 'Enter the six-digit verification code.';
      return;
    }
    if (this.newPassword.length < 12 || this.newPassword.length > 72) {
      this.error = 'Choose a password between 12 and 72 characters.';
      return;
    }
    if (this.newPassword !== this.confirmPassword) {
      this.error = 'The passwords do not match.';
      return;
    }

    this.busy = true;
    this.auth.completePasswordReset(this.email.trim(), this.code, this.newPassword).subscribe({
      next: ({ message }) => {
        this.busy = false;
        this.toast.success(message);
        this.email = '';
        this.code = '';
        this.newPassword = '';
        this.confirmPassword = '';
        void this.router.navigateByUrl('/login');
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'The code could not be verified. Request a new one and try again.');
      }
    });
  }
}
