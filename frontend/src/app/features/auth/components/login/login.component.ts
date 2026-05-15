import { Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../../core/services/auth.service';

type FpStep = 'username' | 'otp' | 'newpass' | 'done';

const PASSWORD_PATTERN = /^(?=.*[A-Z])(?=.*\d).{8,}$/;

@Component({
  selector: 'app-login',
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.scss']
})
export class LoginComponent {

  // ── Normal login ──────────────────────────────────────────────────────────
  form: FormGroup;
  loading    = false;
  hidePass   = true;
  error      = '';

  // ── Forgot-password wizard ────────────────────────────────────────────────
  fpMode              = false;
  fpStep: FpStep      = 'username';

  fpUsername          = '';
  fpUsernameError     = '';

  /** Stores each digit so verifyOtp() can join them — NOT bound to DOM values */
  fpOtpDigits: string[] = ['', '', '', '', '', ''];
  fpOtpError          = '';

  fpNewPass           = '';
  fpConfirmPass       = '';
  fpNewPassError      = '';
  hideNewPass         = true;
  hideConfirmPass     = true;

  fpLoading           = false;

  constructor(
    private fb:     FormBuilder,
    private auth:   AuthService,
    private router: Router
  ) {
    this.form = this.fb.group({
      username: ['', Validators.required],
      password: ['', Validators.required]
    });
  }

  // ── Shared error extractor ────────────────────────────────────────────────
  extractError(err: HttpErrorResponse, fallback: string): string {
    if (err.status === 0) return 'Cannot reach the server. Make sure the backend services are running.';
    const body = err.error;
    if (typeof body === 'string' && body.length) return body;
    if (body && typeof body === 'object') {
      if (typeof body.message === 'string' && body.message) return body.message;
      if (typeof body.error   === 'string' && body.error)   return body.error;
      const msgs = Object.values(body).filter((v): v is string => typeof v === 'string');
      if (msgs.length) return msgs.join('. ');
    }
    return err.message || fallback;
  }

  // ── Normal login ──────────────────────────────────────────────────────────
  submit(): void {
    if (this.form.invalid) return;
    this.loading = true;
    this.error   = '';
    this.auth.login(this.form.value).subscribe({
      next:  () => this.router.navigate(['/dashboard']),
      error: err => { this.error = this.extractError(err, 'Login failed. Please check your credentials.'); this.loading = false; }
    });
  }

  // ── Enter / exit forgot-password mode ────────────────────────────────────
  enterFp(): void {
    this.fpMode          = true;
    this.fpStep          = 'username';
    this.fpUsername      = '';
    this.fpUsernameError = '';
    this.fpOtpDigits     = ['', '', '', '', '', ''];
    this.fpOtpError      = '';
    this.fpNewPass       = '';
    this.fpConfirmPass   = '';
    this.fpNewPassError  = '';
    this.fpLoading       = false;
    this.error           = '';
  }

  exitFp(): void {
    this.fpMode = false;
    this.fpStep = 'username';
  }

  // ── FP Step 1: request OTP ────────────────────────────────────────────────
  requestOtp(): void {
    this.fpUsernameError = '';
    if (!this.fpUsername.trim()) { this.fpUsernameError = 'Please enter your username.'; return; }

    this.fpLoading = true;
    this.auth.requestOtp(this.fpUsername.trim()).subscribe({
      next: () => {
        this.fpLoading   = false;
        this.fpOtpDigits = ['', '', '', '', '', ''];
        this.fpOtpError  = '';
        this.fpStep      = 'otp';
        // Wait for *ngIf to render the boxes, then focus the first one
        setTimeout(() => this.focusBox(0), 80);
      },
      error: err => {
        this.fpUsernameError = this.extractError(err, 'Could not send code. Please try again.');
        this.fpLoading = false;
      }
    });
  }

  // ── OTP DOM helpers ───────────────────────────────────────────────────────
  private getBoxes(): NodeListOf<HTMLInputElement> {
    return document.querySelectorAll<HTMLInputElement>('.otp-box');
  }

  /** Programmatic focus — never calls .select() so it doesn't fight paste */
  private focusBox(index: number): void {
    const boxes = this.getBoxes();
    if (boxes[index]) boxes[index].focus();
  }

  private resetOtpBoxes(): void {
    this.fpOtpDigits = ['', '', '', '', '', ''];
    setTimeout(() => { this.getBoxes().forEach(b => { b.value = ''; }); }, 0);
  }

  // ── User clicks a box — select so typing replaces the current digit ───────
  onOtpClick(event: MouseEvent): void {
    (event.target as HTMLInputElement).select();
  }

  // ── Keyboard handler — owns digit insertion entirely ─────────────────────
  // By calling preventDefault() on digit keys we stop the browser from
  // inserting the character itself; we write it manually and THEN schedule
  // the focus move with setTimeout(0) so it runs after the current event
  // loop tick. This eliminates the "one box behind" / "weird gap" bug.
  onOtpKeyDown(event: KeyboardEvent, index: number): void {
    // Let Tab / arrows pass through unchanged
    if (['Tab', 'ArrowLeft', 'ArrowRight'].includes(event.key)) return;

    const input = event.target as HTMLInputElement;

    // ── Backspace ────────────────────────────────────────────────────────
    if (event.key === 'Backspace') {
      event.preventDefault();
      if (input.value) {
        // Clear current box
        input.value = '';
        this.fpOtpDigits[index] = '';
      } else if (index > 0) {
        // Already empty — move back and clear the previous box
        this.fpOtpDigits[index - 1] = '';
        const boxes = this.getBoxes();
        if (boxes[index - 1]) boxes[index - 1].value = '';
        setTimeout(() => this.focusBox(index - 1), 0);
      }
      return;
    }

    // ── Digit key ────────────────────────────────────────────────────────
    if (/^\d$/.test(event.key)) {
      event.preventDefault();           // we handle the insertion ourselves
      input.value = event.key;
      this.fpOtpDigits[index] = event.key;
      this.fpOtpError = '';

      if (index < 5) {
        setTimeout(() => this.focusBox(index + 1), 0);
      } else {
        setTimeout(() => this.verifyOtp(), 0);
      }
      return;
    }

    // Block everything else except Ctrl/Cmd shortcuts (copy, paste, select-all)
    if (!event.ctrlKey && !event.metaKey) {
      event.preventDefault();
    }
  }

  // ── Input handler — mobile/IME fallback only ──────────────────────────────
  // On desktop, keydown handles everything so this normally does nothing.
  // On mobile (event.key === 'Unidentified') the browser inserts the character
  // before we can stop it, so we read it here instead.
  onOtpInput(event: Event, index: number): void {
    if (this.fpLoading) return;

    const input = event.target as HTMLInputElement;
    const raw   = input.value;

    // Multi-char value = paste arriving via input event on some mobile browsers
    if (raw.length > 1) {
      const digits = raw.replace(/\D/g, '');
      input.value = '';
      this.fpOtpDigits[index] = '';
      if (digits) this.distributeDigits(digits, index);
      return;
    }

    // Single char from mobile IME
    const digit = raw.replace(/\D/g, '');
    input.value             = digit;
    this.fpOtpDigits[index] = digit;
    this.fpOtpError         = '';

    if (!digit) return;

    if (index < 5) {
      setTimeout(() => this.focusBox(index + 1), 0);
    } else {
      setTimeout(() => this.verifyOtp(), 0);
    }
  }

  // ── Paste handler ─────────────────────────────────────────────────────────
  onOtpPaste(event: ClipboardEvent, index: number): void {
    event.preventDefault();
    const raw    = event.clipboardData?.getData('text') ?? '';
    const digits = raw.replace(/\D/g, '');
    if (!digits) return;
    this.distributeDigits(digits, index);
  }

  // ── Distribute a string of digits across boxes from startIndex ────────────
  private distributeDigits(digits: string, startIndex: number): void {
    const boxes    = this.getBoxes();
    let lastFilled = startIndex;

    for (let i = 0; i < digits.length && startIndex + i < 6; i++) {
      const boxIdx = startIndex + i;
      const d      = digits[i];
      this.fpOtpDigits[boxIdx] = d;
      if (boxes[boxIdx]) boxes[boxIdx].value = d;
      lastFilled = boxIdx;
    }

    this.fpOtpError = '';
    const nextIdx = lastFilled + 1;

    if (nextIdx < 6) {
      setTimeout(() => this.focusBox(nextIdx), 0);
    } else {
      setTimeout(() => this.verifyOtp(), 0);
    }
  }

  // ── FP Step 2: verify OTP (called automatically or manually) ─────────────
  verifyOtp(): void {
    const code = this.fpOtpDigits.join('');
    if (code.length < 6) { this.fpOtpError = 'Please fill all 6 boxes.'; return; }

    this.fpLoading = true;
    this.auth.verifyOtp(this.fpUsername.trim(), code).subscribe({
      next: () => {
        this.fpLoading  = false;
        this.fpOtpError = '';
        this.fpStep     = 'newpass';
      },
      error: err => {
        this.fpLoading = false;
        this.fpOtpError = this.extractError(err, 'Incorrect code. Please try again.');
        this.resetOtpBoxes();
        setTimeout(() => this.focusBox(0), 80);
      }
    });
  }

  // ── FP Step 3: set new password ───────────────────────────────────────────
  submitNewPassword(): void {
    this.fpNewPassError = '';
    const np = this.fpNewPass.trim();
    const cp = this.fpConfirmPass.trim();

    if (!np)                        { this.fpNewPassError = 'Please enter a new password.'; return; }
    if (!PASSWORD_PATTERN.test(np)) { this.fpNewPassError = 'Min 8 chars, 1 uppercase letter, 1 digit.'; return; }
    if (np !== cp)                  { this.fpNewPassError = 'Passwords do not match.'; return; }

    this.fpLoading = true;
    const otp = this.fpOtpDigits.join('');
    this.auth.resetPasswordWithOtp(this.fpUsername.trim(), otp, np).subscribe({
      next: () => {
        this.fpLoading = false;
        this.fpStep    = 'done';
        setTimeout(() => this.exitFp(), 3000);
      },
      error: err => {
        this.fpLoading = false;
        const msg = this.extractError(err, 'Password reset failed. Please try again.');
        if (/otp|code|incorrect/i.test(msg)) {
          this.fpStep     = 'otp';
          this.fpOtpError = msg;
          this.resetOtpBoxes();
          setTimeout(() => this.focusBox(0), 120);
        } else {
          this.fpNewPassError = msg;
        }
      }
    });
  }

  // ── FP: go back one step ──────────────────────────────────────────────────
  fpBack(): void {
    if      (this.fpStep === 'otp')     this.fpStep = 'username';
    else if (this.fpStep === 'newpass') { this.fpStep = 'otp'; setTimeout(() => this.focusBox(0), 80); }
  }

  // ── trackBy for *ngFor OTP boxes — prevents Angular destroying/recreating
  // the <input> elements when fpOtpDigits values change, which would wipe
  // the DOM value we set manually in onOtpKeyDown.
  trackByIndex(index: number): number { return index; }

  // ── Password-strength helper (used in step 3) ────────────────────────────
  get passwordStrength(): 'weak' | 'fair' | 'strong' {
    const p = this.fpNewPass;
    if (!p || p.length < 8) return 'weak';
    const score = [p.length >= 10, /[A-Z]/.test(p), /\d/.test(p), /[^A-Za-z0-9]/.test(p)]
                    .filter(Boolean).length;
    return score >= 3 ? 'strong' : score >= 2 ? 'fair' : 'weak';
  }
}
