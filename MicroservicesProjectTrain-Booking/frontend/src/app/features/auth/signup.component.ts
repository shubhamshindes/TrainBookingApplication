import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';

@Component({
  selector: 'rail-signup',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './signup.component.html'
})
export class SignupComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  userName = '';
  email = '';
  phoneNumber = '';
  password = '';
  busy = false;
  verificationBusy = false;
  accountCreated = false;
  code = '';
  codeSent = false;
  error = '';
  notice = '';

  submit(): void {
    this.error = '';
    this.busy = true;
    this.auth.register(this.userName.trim(), this.email.trim(), this.phoneNumber.trim(), this.password).subscribe({
      next: () => {
        this.busy = false;
        this.accountCreated = true;
        this.password = '';
        this.requestEmailCode();
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'We could not create your account. Please try again.');
      }
    });
  }

  requestEmailCode(): void {
    this.error = '';
    this.verificationBusy = true;
    this.auth.requestEmailVerificationCode(this.userName.trim()).subscribe({
      next: ({ message }) => {
        this.verificationBusy = false;
        this.codeSent = true;
        this.notice = message;
      },
      error: (error: unknown) => {
        this.verificationBusy = false;
        this.error = apiError(error, 'Your account was created, but we could not send the email code. Try again.');
      }
    });
  }

  verifyEmail(): void {
    this.error = '';
    if (!/^\d{6}$/.test(this.code)) {
      this.error = 'Enter the six-digit email code.';
      return;
    }

    this.verificationBusy = true;
    this.auth.verifyEmailCode(this.userName.trim(), this.code).subscribe({
      next: () => {
        this.verificationBusy = false;
        void this.router.navigateByUrl('/login?registered=1');
      },
      error: (error: unknown) => {
        this.verificationBusy = false;
        this.error = apiError(error, 'The SMS code could not be verified. Request a new code and try again.');
      }
    });
  }
}
