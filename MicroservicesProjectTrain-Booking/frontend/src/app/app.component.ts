import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { SiteHeaderComponent } from './layout/site-header.component';
import { SiteFooterComponent } from './layout/site-footer.component';
import { ToastComponent } from './layout/toast.component';

@Component({
  selector: 'rail-root',
  standalone: true,
  imports: [RouterOutlet, SiteHeaderComponent, SiteFooterComponent, ToastComponent],
  templateUrl: './app.component.html'
})
export class AppComponent {}
