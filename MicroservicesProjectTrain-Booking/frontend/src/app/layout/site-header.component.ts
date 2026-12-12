import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { ToastService } from '../core/toast.service';

@Component({
  selector: 'rail-site-header',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  templateUrl: './site-header.component.html'
})
export class SiteHeaderComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  mobileMenuOpen = false;

  ngOnInit(): void {
    this.auth.ensureSession().subscribe();
  }

  signOut(): void {
    this.auth.logout();
    this.mobileMenuOpen = false;
    void this.router.navigateByUrl('/');
    this.toast.success('You are signed out.');
  }

  closeMenu(): void {
    this.mobileMenuOpen = false;
  }
}
