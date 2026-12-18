import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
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
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  userName = '';
  password = '';
  busy = false;
  error = '';

  get adminPortal(): boolean {
    return this.route.snapshot.data['adminPortal'] === true;
  }

  submit(): void {
    this.error = '';
    this.busy = true;
    this.auth.login(this.userName.trim(), this.password).subscribe({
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
        this.error = apiError(error, 'We could not sign you in. Check your details and try again.');
      }
    });
  }
}
