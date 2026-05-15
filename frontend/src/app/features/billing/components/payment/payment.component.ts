import { Component, OnInit } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar';
import { BillingService } from '../../services/billing.service';
import { Invoice } from '../../models/billing.model';

@Component({
  selector: 'app-payment',
  templateUrl: './payment.component.html',
  styleUrls: ['./payment.component.scss']
})
export class PaymentComponent implements OnInit {
  form!: FormGroup;
  invoice: Invoice | null = null;
  loading = false;
  fetching = true;
  invoiceId!: number;
  step: 'form' | 'confirm' | 'success' = 'form';
  methods = ['CREDIT_CARD', 'DEBIT_CARD', 'UPI'];

  readonly methodLabels: Record<string, string> = {
    CREDIT_CARD: 'Credit Card',
    DEBIT_CARD: 'Debit Card',
    UPI: 'UPI'
  };

  readonly methodIcons: Record<string, string> = {
    CREDIT_CARD: 'credit_card',
    DEBIT_CARD: 'credit_card',
    UPI: 'account_balance_wallet'
  };

  private readonly cardNumberValidator = (control: AbstractControl): ValidationErrors | null => {
    const digits = (control.value ?? '').replace(/\s/g, '');
    return /^\d{16}$/.test(digits) ? null : { cardNumber: true };
  };

  private readonly expiryValidator = (control: AbstractControl): ValidationErrors | null => {
    const val = (control.value ?? '').trim();
    if (!/^\d{2}\/\d{2}$/.test(val)) return { expiryDate: true };
    const [mm, yy] = val.split('/').map(Number);
    if (mm < 1 || mm > 12) return { expiryDate: true };
    const now = new Date();
    const expYear = 2000 + yy;
    if (expYear < now.getFullYear() || (expYear === now.getFullYear() && mm < now.getMonth() + 1)) {
      return { expiryExpired: true };
    }
    return null;
  };

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private billingService: BillingService,
    private snack: MatSnackBar
  ) {}

  ngOnInit(): void {
    this.invoiceId = Number(this.route.snapshot.paramMap.get('invoiceId'));
    this.form = this.fb.group({
      invoiceId:     [this.invoiceId],
      paymentMethod: ['UPI', Validators.required],
      amount:        [null, [Validators.required, Validators.min(1)]],
      cardNumber:    [''],
      cardHolder:    [''],
      expiryDate:    [''],
      cvv:           [''],
    });

    this.form.get('paymentMethod')!.valueChanges.subscribe(method => {
      this.updateCardValidators(method);
    });

    this.billingService.getInvoiceById(this.invoiceId).subscribe({
      next: inv => {
        this.invoice = inv;
        this.form.patchValue({ amount: inv.amount });
        this.fetching = false;
      },
      error: () => { this.fetching = false; }
    });
  }

  private updateCardValidators(method: string): void {
    const isCard = method === 'CREDIT_CARD' || method === 'DEBIT_CARD';
    const defs: { name: string; v: any[] }[] = [
      { name: 'cardNumber', v: isCard ? [Validators.required, this.cardNumberValidator] : [] },
      { name: 'cardHolder', v: isCard ? [Validators.required, Validators.pattern(/^[A-Za-z\s'-]+$/)] : [] },
      { name: 'expiryDate', v: isCard ? [Validators.required, this.expiryValidator] : [] },
      { name: 'cvv',        v: isCard ? [Validators.required, Validators.pattern(/^\d{3,4}$/)] : [] },
    ];
    defs.forEach(({ name, v }) => {
      const ctrl = this.form.get(name)!;
      if (v.length) ctrl.setValidators(v); else ctrl.clearValidators();
      ctrl.updateValueAndValidity();
    });
  }

  get isCardMethod(): boolean {
    const m = this.form?.get('paymentMethod')?.value as string;
    return m === 'CREDIT_CARD' || m === 'DEBIT_CARD';
  }

  get selectedMethodLabel(): string {
    return this.methodLabels[this.form?.get('paymentMethod')?.value] ?? '';
  }

  get selectedMethodIcon(): string {
    return this.methodIcons[this.form?.get('paymentMethod')?.value] ?? 'payment';
  }

  get maskedCard(): string {
    const raw = (this.form?.get('cardNumber')?.value ?? '').replace(/\s/g, '');
    return raw.length >= 4 ? `•••• •••• •••• ${raw.slice(-4)}` : '';
  }

  onCardNumberInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const digits = input.value.replace(/\D/g, '').slice(0, 16);
    const formatted = digits.replace(/(.{4})/g, '$1 ').trim();
    input.value = formatted;
    this.form.get('cardNumber')!.setValue(formatted, { emitEvent: false });
    this.form.get('cardNumber')!.updateValueAndValidity();
  }

  onExpiryInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const digits = input.value.replace(/\D/g, '').slice(0, 4);
    const formatted = digits.length > 2 ? digits.slice(0, 2) + '/' + digits.slice(2) : digits;
    input.value = formatted;
    this.form.get('expiryDate')!.setValue(formatted, { emitEvent: false });
    this.form.get('expiryDate')!.updateValueAndValidity();
  }

  onCvvInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    input.value = input.value.replace(/\D/g, '').slice(0, 4);
    this.form.get('cvv')!.setValue(input.value, { emitEvent: false });
  }

  review(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.step = 'confirm';
  }

  goBack(): void {
    this.step = 'form';
  }

  pay(): void {
    this.loading = true;
    const { cardNumber, cardHolder, expiryDate, cvv, ...paymentData } = this.form.value;
    this.billingService.submitPayment(paymentData).subscribe({
      next: () => {
        this.loading = false;
        this.step = 'success';
      },
      error: () => {
        this.loading = false;
        this.snack.open('Payment failed. Please try again.', 'Close', { panelClass: 'snack-error' });
      }
    });
  }

  viewInvoices(): void {
    this.router.navigate(['/billing']);
  }
}
