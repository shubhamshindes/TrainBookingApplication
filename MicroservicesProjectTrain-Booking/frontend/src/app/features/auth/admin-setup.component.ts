import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApiService } from '../../core/auth-api.service';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';

@Component({
  selector: 'rail-admin-setup',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-setup.component.html'
})
export class AdminSetupComponent implements OnInit {
  private readonly authApi = inject(AuthApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  userName = '';
  email = '';
  password = '';
  bootstrapToken = '';
  available = false;
  loading = true;
  busy = false;
  error = '';

  ngOnInit(): void {
    this.authApi.getAdminBootstrapStatus().subscribe({
      next: ({ available }) => {
        this.available = available;
        this.loading = false;
      },
      error: (error: unknown) => {
        this.loading = false;
        this.error = apiError(error, 'Administrator setup status could not be checked.');
      }
    });
  }

  submit(): void {
    if (!this.available || this.busy) {
      return;
    }
    this.error = '';
    this.busy = true;
    this.authApi.bootstrapFirstAdmin(
      this.userName.trim(), this.email.trim(), this.password, this.bootstrapToken
    ).subscribe({
      next: () => this.auth.login(this.userName.trim(), this.password).subscribe({
        next: () => {
          this.busy = false;
          void this.router.navigateByUrl('/admin');
        },
        error: (error: unknown) => {
          this.busy = false;
          this.error = apiError(error, 'The admin account was created, but sign-in failed. Use the administrator sign-in page.');
        }
      }),
      error: (error: unknown) => {
        this.busy = false;
        this.error = apiError(error, 'Administrator setup could not be completed.');
      }
    });
  }
}
