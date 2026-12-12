import { Injectable, signal } from '@angular/core';

export interface Notice {
  kind: 'success' | 'error';
  text: string;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly notice = signal<Notice | null>(null);
  private timer?: ReturnType<typeof setTimeout>;

  success(text: string): void {
    this.show('success', text);
  }
  error(text: string): void {
    this.show('error', text);
  }
  dismiss(): void {
    this.notice.set(null);
    if (this.timer) {
      clearTimeout(this.timer);
    }
  }
  private show(kind: Notice['kind'], text: string): void {
    this.notice.set({ kind, text });
    if (this.timer) {
      clearTimeout(this.timer);
    }
    this.timer = setTimeout(() => this.notice.set(null), 5000);
  }
}
