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
  password = '';
  busy = false;
  error = '';

  submit(): void {
    this.error = '';
    this.busy = true;
    this.auth.register(this.userName.trim(), this.email.trim(), this.password).subscribe({
      next: () => {
        this.busy = false;
        void this.router.navigateByUrl('/trains');
      },
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'We could not create your account. Please try again.');
      }
    });
  }
}
