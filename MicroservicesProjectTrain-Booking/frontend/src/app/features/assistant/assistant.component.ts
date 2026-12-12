import { CommonModule } from '@angular/common';
import { Component, inject, OnDestroy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AssistantApiService, AssistantTurn } from '../../core/assistant-api.service';

interface AssistantMessage {
  role: 'assistant' | 'user';
  text: string;
  sources?: string[];
  liveDataUpdatedAt?: string | null;
}

@Component({
  selector: 'rail-assistant',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <main class="page-width assistant-page">
      <header class="assistant-heading">
        <p class="section-kicker">TRACKLINE SUPPORT</p>
        <h1>Travel help, <em>when you need it.</em></h1>
        <p>Ask about your bookings, current trains and seats, or how the app works.</p>
      </header>

      <section class="assistant-card" aria-label="Travel help chat">
        <div class="assistant-card-head">
          <div class="assistant-avatar" aria-hidden="true">T</div>
          <div>
            <strong>Trackline assistant</strong>
            <span>Booking and policy help</span>
          </div>
          <span class="assistant-status"><i></i> Live + help</span>
        </div>

        <div class="assistant-messages" role="log" aria-live="polite" aria-relevant="additions">
          <article *ngFor="let message of messages" class="assistant-message"
                   [class.user-message]="message.role === 'user'">
            <p>{{ message.text }}</p>
            <div *ngIf="message.sources?.length" class="assistant-sources">
              <span>Sources</span>
              <span *ngFor="let source of message.sources" class="source-chip">{{ source }}</span>
            </div>
            <span *ngIf="message.liveDataUpdatedAt" class="live-data-time">
              Live data checked {{ message.liveDataUpdatedAt | date:'shortTime' }}
            </span>
          </article>
          <article *ngIf="busy" class="assistant-message pending-message" aria-label="Assistant is responding">
            <span class="typing-indicator" aria-hidden="true"></span>
            <span class="typing-dots" role="status" aria-live="polite">{{ busyMessage }}</span>
          </article>
        </div>

        <section *ngIf="messages.length === 1 && !busy" class="suggested-questions"
                 aria-labelledby="suggested-questions-title">
          <div class="suggested-questions-heading">
            <h2 id="suggested-questions-title">Try asking</h2>
            <span>Choose a question to get started</span>
          </div>
          <div class="suggested-question-list">
            <button *ngFor="let question of suggestedQuestions" class="suggested-question"
                    type="button" (click)="askSuggested(question)" [disabled]="busy">
              <span>{{ question }}</span>
              <span class="suggested-question-arrow" aria-hidden="true">↗</span>
            </button>
          </div>
        </section>

        <form class="assistant-form" (ngSubmit)="send()">
          <label class="sr-only" for="assistant-question">Your question</label>
          <textarea id="assistant-question" name="question" [(ngModel)]="draft"
                    maxlength="2000" rows="2" [disabled]="busy"
                    placeholder="Ask a question about booking or help…"></textarea>
          <div class="assistant-form-foot">
            <span>Up to 2,000 characters</span>
            <button class="button button-dark" type="submit" [disabled]="busy || !draft.trim()">
              {{ busy ? 'Sending…' : 'Ask assistant' }} <span aria-hidden="true">↗</span>
            </button>
          </div>
        </form>
      </section>
      <p class="assistant-note">Ask for current seat availability or your bookings for a live lookup. Use Find trains or My bookings to make changes. Fares and travel dates are not provided by the current API; payments and refunds are sandbox records only. Do not share card details.</p>
    </main>
  `,
  styles: [`
    .assistant-page { max-width: 960px; padding-top: 20px; padding-bottom: 32px; }
    .assistant-heading { max-width: 620px; margin: 0 auto 16px; text-align: center; }
    .assistant-heading .section-kicker { margin: 0 0 6px; }
    .assistant-heading h1 { margin: 0; color: var(--forest); font-size: clamp(26px, 3.4vw, 36px); line-height: 1.08; letter-spacing: -1.1px; }
    .assistant-heading h1 em { color: #6c8036; font-family: var(--font-serif); font-style: italic; font-weight: 400; letter-spacing: -.3px; }
    .assistant-heading > p:last-child { margin: 7px 0 0; color: var(--muted); font-size: 13.5px; line-height: 1.5; }
    .assistant-card { max-width: 840px; margin: 0 auto; overflow: hidden; border: 1px solid var(--line); border-radius: 14px; background: var(--surface); box-shadow: var(--shadow-md); }
    .assistant-card-head { min-height: 58px; display: flex; align-items: center; gap: 11px; padding: 11px 18px; border-bottom: 1px solid #edf0ea; }
    .assistant-avatar { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; background: var(--forest); color: var(--lime); font-family: var(--font-serif); font-size: 20px; }
    .assistant-card-head strong, .assistant-card-head span { display: block; }
    .assistant-card-head strong { color: var(--ink); font-size: 14px; font-weight: 700; }
    .assistant-card-head div:nth-child(2) span { margin-top: 1px; color: var(--subtle); font-size: 12px; }
    .assistant-status { margin-left: auto; display: inline-flex !important; align-items: center; gap: 6px; padding: 4px 9px; border-radius: 999px; background: #eff4e5; color: #476036; font-size: 11px; font-weight: 600; }
    .assistant-status i { width: 6px; height: 6px; border-radius: 50%; background: #83a13b; }
    .assistant-messages { min-height: 150px; max-height: 36vh; overflow-y: auto; display: flex; flex-direction: column; gap: 11px; padding: 16px 18px; background: var(--surface-soft); }
    .assistant-message { max-width: min(85%, 620px); align-self: flex-start; padding: 11px 14px; border: 1px solid var(--line); border-radius: 6px 12px 12px 12px; background: var(--surface); color: #2b3d33; box-shadow: var(--shadow-sm); }
    .assistant-message p { margin: 0; white-space: pre-wrap; font-size: 13.5px; line-height: 1.55; }
    .assistant-message.user-message { align-self: flex-end; border-color: #d6e4c1; border-radius: 12px 6px 12px 12px; background: #ecf3df; color: #21382d; }
    .assistant-sources { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin-top: 9px; padding-top: 8px; border-top: 1px solid #edf0ea; }
    .assistant-sources > span:first-child { margin-right: 3px; color: var(--subtle); font-size: 10px; font-weight: 700; text-transform: uppercase; letter-spacing: .6px; }
    .source-chip { padding: 3px 8px; border-radius: 20px; background: #eef3e4; color: #475e38; font-size: 11px; font-weight: 600; }
    .live-data-time { display: block; margin-top: 6px; color: var(--subtle); font-size: 11px; }
    .pending-message { display: flex; align-items: center; gap: 9px; color: var(--muted); }
    .typing-indicator { width: 13px; height: 13px; flex: 0 0 auto; border: 2px solid #dfe7d6; border-top-color: #7c933f; border-radius: 50%; animation: assistant-spin .8s linear infinite; }
    .typing-dots { font-size: 13px; }
    @keyframes assistant-spin { to { transform: rotate(360deg); } }
    .suggested-questions { padding: 2px 18px 14px; background: var(--surface-soft); }
    .suggested-questions-heading { display: flex; align-items: baseline; gap: 8px; margin-bottom: 8px; }
    .suggested-questions-heading h2 { margin: 0; color: #475e38; font-size: 11.5px; font-weight: 700; text-transform: uppercase; letter-spacing: .6px; }
    .suggested-questions-heading span { color: var(--subtle); font-size: 11.5px; }
    .suggested-question-list { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 7px; }
    .suggested-question { min-height: 36px; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 7px 10px; border: 1px solid var(--line); border-radius: 8px; background: var(--surface); color: #32443a; text-align: left; font: inherit; font-size: 12px; font-weight: 500; line-height: 1.35; cursor: pointer; transition: border-color .15s ease, background .15s ease, transform .15s ease; }
    .suggested-question:hover:not(:disabled) { transform: translateY(-1px); border-color: #9fb378; background: #f7f9f2; }
    .suggested-question:focus-visible { outline: 2px solid #87984c; outline-offset: 2px; }
    .suggested-question:disabled { cursor: default; opacity: .65; }
    .suggested-question-arrow { flex: 0 0 auto; color: #798e3d; font-size: 13px; }
    .assistant-form { padding: 12px 18px 14px; border-top: 1px solid #edf0ea; background: var(--surface); }
    .assistant-form textarea { width: 100%; resize: vertical; border: 0; outline: 0; background: transparent; color: var(--ink); font: inherit; font-size: 13.5px; line-height: 1.45; }
    .assistant-form textarea::placeholder { color: #95a098; }
    .assistant-form-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 6px; }
    .assistant-form-foot > span { color: var(--subtle); font-size: 11.5px; }
    .assistant-form-foot .button { min-height: 36px; }
    .assistant-note { max-width: 840px; margin: 10px auto 0; color: var(--subtle); font-size: 11.5px; line-height: 1.45; text-align: center; }
    .sr-only { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip: rect(0, 0, 0, 0); white-space: nowrap; border: 0; }
    @media (max-width: 860px) {
      .suggested-question-list { grid-template-columns: repeat(2, minmax(0, 1fr)); }
    }
    @media (max-width: 640px) {
      .assistant-page { width: calc(100% - 28px); padding-top: 18px; }
      .assistant-card-head { padding: 11px 14px; }
      .assistant-messages { min-height: 180px; padding: 13px; }
      .assistant-message { max-width: 93%; }
      .suggested-questions { padding: 0 13px 12px; }
      .suggested-question-list { grid-template-columns: 1fr; }
      .assistant-form { padding: 11px 14px; }
    }
  `]
})
export class AssistantComponent implements OnDestroy {
  private readonly assistant = inject(AssistantApiService);

  readonly suggestedQuestions = [
    'Show me all trains right now',
    'Find trains from Delhi to Mumbai',
    'How do I search trains by route?',
    'How do I refresh available seats?',
    'How do I book seats?',
    'Where do I see my bookings?',
    'How do I find a booking by ID?',
    'What happens when I cancel a booking?',
    'Does cancellation issue a refund?',
    'Does the app charge my card?',
    'How do sandbox refunds work?',
    'Are travel dates and fares available?',
    'What cancellation deadline applies?',
    'What refund amount will I receive?'
  ];

  readonly messages: AssistantMessage[] = [{
    role: 'assistant',
    text: 'Hello! Ask me about booking or the help topics available in Trackline.'
  }];
  draft = '';
  busy = false;
  busyMessage = 'Checking the help guide...';
  private progressTimer?: ReturnType<typeof setTimeout>;

  askSuggested(question: string): void {
    if (this.busy) return;
    this.draft = question;
    this.send();
  }

  send(): void {
    const question = this.draft.trim();
    if (!question || this.busy) return;

    const history: AssistantTurn[] = this.messages
      .filter((message) => !message.liveDataUpdatedAt
        && !message.sources?.includes('Your current bookings')
        && !message.sources?.includes('Live train service'))
      .slice(-8)
      .map((message) => ({ role: message.role, text: message.text }));
    this.messages.push({ role: 'user', text: question });
    this.draft = '';
    this.busy = true;
    this.busyMessage = 'Checking the help guide...';
    this.progressTimer = setTimeout(() => {
      if (this.busy) this.busyMessage = 'Putting together a concise answer...';
    }, 1200);

    this.assistant.ask(question, history).subscribe({
      next: (reply) => {
        this.clearProgressTimer();
        this.messages.push({
          role: 'assistant',
          text: reply.answer || 'I could not find an answer in the help documents.',
          sources: reply.sources ?? [],
          liveDataUpdatedAt: reply.liveDataUpdatedAt
        });
        this.busy = false;
      },
      error: () => {
        this.clearProgressTimer();
        this.messages.push({
          role: 'assistant',
          text: 'The help assistant is unavailable right now. Please try again later.'
        });
        this.busy = false;
      }
    });
  }

  private clearProgressTimer(): void {
    if (this.progressTimer) {
      clearTimeout(this.progressTimer);
      this.progressTimer = undefined;
    }
  }

  ngOnDestroy(): void {
    this.clearProgressTimer();
  }
}
