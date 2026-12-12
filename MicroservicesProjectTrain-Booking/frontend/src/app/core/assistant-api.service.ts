import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface AssistantReply {
  answer: string;
  sources: string[];
  liveDataUpdatedAt?: string | null;
}

export interface AssistantTurn {
  role: 'assistant' | 'user';
  text: string;
}

@Injectable({ providedIn: 'root' })
export class AssistantApiService {
  private readonly http = inject(HttpClient);

  ask(question: string, history: AssistantTurn[] = []): Observable<AssistantReply> {
    return this.http.post<AssistantReply>('/api/bookings/assistant/ask', { question, history });
  }
}
