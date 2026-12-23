import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';

@Component({
  selector: 'rail-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './login.component.html'
})
export class LoginComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  userName = '';
  password = '';
  channel: 'EMAIL' | 'SMS' = 'EMAIL';
  code = '';
  codeSent = false;
  busy = false;
  error = '';
  notice = '';

  ngOnInit(): void {
    const requestedChannel = this.route.snapshot.queryParamMap.get('channel')?.toUpperCase();
    if (requestedChannel === 'EMAIL' || requestedChannel === 'SMS') {
      this.channel = requestedChannel;
    }
    if (this.route.snapshot.queryParamMap.has('registered')) {
      this.notice = `Your account is ready. Sign in using ${this.channel === 'SMS' ? 'SMS' : 'email'} verification.`;
    } else if (this.route.snapshot.queryParamMap.has('created')) {
      this.notice = 'The administrator account is ready. Sign in to receive a verification code.';
    }
  }

  get adminPortal(): boolean {
    return this.route.snapshot.data['adminPortal'] === true;
  }

  submit(): void {
    if (this.codeSent) {
      this.verifyCode();
      return;
    }
    this.requestCode();
  }

  requestCode(): void {
    this.error = '';
    this.busy = true;
    this.auth.requestLoginCode(this.userName.trim(), this.password, this.channel).subscribe({
      next: ({ channel, message }) => {
        this.busy = false;
        this.channel = channel;
        this.codeSent = true;
        this.notice = message;
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'We could not verify your sign-in details. Check them and try again.');
      }
    });
  }

  verifyCode(): void {
    this.error = '';
    if (!/^\d{6}$/.test(this.code)) {
      this.error = 'Enter the six-digit verification code.';
      return;
    }
    this.busy = true;
    this.auth.verifyLoginCode(this.userName.trim(), this.code).subscribe({
      next: () => {
        this.busy = false;
        if (this.adminPortal && !this.auth.isAdmin()) {
          this.auth.logout();
          this.error = 'This account does not have administrator access.';
          return;
        }
        const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
        const destination = returnUrl?.startsWith('/') && !returnUrl.startsWith('//')
          ? returnUrl
          : this.adminPortal ? '/admin' : '/trains';
        void this.router.navigateByUrl(destination);
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'The code could not be verified. Sign in again and request a new code.');
      }
    });
  }

  useAnotherMethod(): void {
    this.codeSent = false;
    this.code = '';
    this.notice = '';
    this.error = '';
  }
}
