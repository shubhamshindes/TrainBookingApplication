import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { apiError } from '../../core/api-error';
import { ToastService } from '../../core/toast.service';
import { UserApiService } from '../../core/user-api.service';
import { User } from '../../core/models';

@Component({
  selector: 'rail-user-management',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './user-management.component.html'
})
export class UserManagementComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly usersApi = inject(UserApiService);
  private readonly toast = inject(ToastService);
  users: User[] = [];

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.usersApi.getAll().subscribe({
      next: (users) => this.users = users ?? [],
      error: (error: unknown) => this.toast.error(apiError(error, 'Passenger list could not be loaded.'))
    });
  }

  save(user: User): void {
    this.usersApi.update(user.id, {
      userName: user.userName.trim(),
      email: user.email.trim(),
      roles: user.roles
    }).subscribe({
      next: () => this.toast.success('User details saved.'),
      error: (error: unknown) => this.toast.error(apiError(error, 'User details could not be saved.'))
    });
  }

  remove(user: User): void {
    if (user.id === this.auth.user()?.id || !window.confirm('Delete the account for ' + user.userName + '?')) {
      return;
    }
    this.usersApi.delete(user.id).subscribe({
      next: () => {
        this.users = this.users.filter((item) => item.id !== user.id);
        this.toast.success('User account deleted.');
      },
      error: (error: unknown) => this.toast.error(apiError(error, 'This user could not be deleted.'))
    });
  }
}
