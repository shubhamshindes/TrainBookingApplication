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
  newPassword = '';
  busy = false;
  error = '';

  submit(): void {
    this.error = '';
    this.busy = true;
    this.auth.resetPassword(this.email.trim(), this.newPassword).subscribe({
      next: () => {
        this.busy = false;
        this.toast.success('Password updated. You can sign in with it now.');
        this.email = '';
        this.newPassword = '';
        void this.router.navigateByUrl('/login');
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'We could not update that password.');
      }
    });
  }
}
