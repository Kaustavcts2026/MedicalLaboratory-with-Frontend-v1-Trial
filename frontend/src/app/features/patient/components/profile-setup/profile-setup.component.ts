import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { PatientService } from '../../services/patient.service';
import { AddressMapPickerComponent } from '../address-map-picker/address-map-picker.component';
import { patientAgeValidator, patientEmailValidator } from '../../validators/patient-form.validators';

const NAME_PATTERN = /^[A-Za-z\s'-]+$/;

// minDigits / maxDigits: subscriber number length AFTER the country code.
// Sources: ITU-T E.164 national numbering plans.
export const COUNTRY_CODES: { code: string; flag: string; name: string; minDigits: number; maxDigits: number }[] = [
  { code: '+91',  flag: '🇮🇳', name: 'India',     minDigits: 10, maxDigits: 10 }, // 10-digit mobile/landline
  { code: '+1',   flag: '🇺🇸', name: 'USA',       minDigits: 10, maxDigits: 10 }, // NPA-NXX-XXXX
  { code: '+44',  flag: '🇬🇧', name: 'UK',        minDigits: 9,  maxDigits: 10 }, // mobile 10, some geo 9
  { code: '+61',  flag: '🇦🇺', name: 'Australia', minDigits: 9,  maxDigits: 9  }, // mobile & landline 9
  { code: '+971', flag: '🇦🇪', name: 'UAE',       minDigits: 8,  maxDigits: 9  }, // mobile 9, landline 8
  { code: '+65',  flag: '🇸🇬', name: 'Singapore', minDigits: 8,  maxDigits: 8  }, // all numbers 8
];

@Component({
  selector: 'app-profile-setup',
  templateUrl: './profile-setup.component.html',
  styleUrls: ['./profile-setup.component.scss']
})
export class ProfileSetupComponent implements OnInit {
  form: FormGroup;
  loading = false;
  checking = true;
  countryCodes = COUNTRY_CODES;

  constructor(
    private fb: FormBuilder,
    private patientService: PatientService,
    private router: Router,
    private dialog: MatDialog
  ) {
    this.form = this.fb.group({
      firstName:   ['', [Validators.required, Validators.pattern(NAME_PATTERN)]],
      middleName:  ['', [Validators.pattern(NAME_PATTERN)]],
      lastName:    ['', [Validators.required, Validators.pattern(NAME_PATTERN)]],
      age:         [null, [Validators.required, patientAgeValidator]],
      gender:      ['', Validators.required],
      email:       ['', [Validators.required, patientEmailValidator]],
      countryCode: ['+91', Validators.required],
      phoneNumber: ['', [Validators.required, Validators.pattern(/^\d{10}$/)]],
      address:     ['', Validators.required]
    });
  }

  private phonePatternFor(code: string): RegExp {
    const entry = COUNTRY_CODES.find(c => c.code === code);
    if (!entry) return /^\d{10}$/;
    return entry.minDigits === entry.maxDigits
      ? new RegExp(`^\\d{${entry.minDigits}}$`)
      : new RegExp(`^\\d{${entry.minDigits},${entry.maxDigits}}$`);
  }

  get phoneMaxLength(): number {
    const code = this.form?.get('countryCode')?.value;
    return COUNTRY_CODES.find(c => c.code === code)?.maxDigits ?? 10;
  }

  get phoneHint(): string {
    const code = this.form?.get('countryCode')?.value;
    const entry = COUNTRY_CODES.find(c => c.code === code);
    if (!entry) return '10-digit number';
    return entry.minDigits === entry.maxDigits
      ? `${entry.minDigits}-digit number`
      : `${entry.minDigits}–${entry.maxDigits} digit number`;
  }

  onPhoneInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const max = this.phoneMaxLength;
    input.value = input.value.replace(/\D/g, '').slice(0, max);
    this.form.get('phoneNumber')!.setValue(input.value, { emitEvent: false });
  }

  onAgeInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    input.value = input.value.replace(/\D/g, '').slice(0, 3);
    this.form.get('age')!.setValue(input.value, { emitEvent: false });
  }

  get fullPhone(): string {
    const cc = this.form.get('countryCode')?.value ?? '+91';
    const num = this.form.get('phoneNumber')?.value ?? '';
    return num ? `${cc}${num}` : '';
  }

  ngOnInit(): void {
    // If the patient already has a profile (e.g., browser back after setup),
    // redirect to the profile page instead of allowing a duplicate POST.
    this.patientService.getProfile(true).subscribe({
      next: () => this.router.navigate(['/patient/profile'], { replaceUrl: true }),
      error: () => { this.checking = false; }
    });

    this.form.get('countryCode')!.valueChanges.subscribe(code => {
      const phoneCtrl = this.form.get('phoneNumber')!;
      phoneCtrl.setValidators([Validators.required, Validators.pattern(this.phonePatternFor(code))]);
      phoneCtrl.updateValueAndValidity();
    });
  }

  openMapPicker(): void {
    const ref = this.dialog.open(AddressMapPickerComponent, {
      data: this.form.get('address')?.value ?? '',
      maxWidth: '700px',
      width: '95vw'
    });
    ref.afterClosed().subscribe((address: string | null) => {
      if (address) this.form.get('address')!.setValue(address);
    });
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading = true;
    const { countryCode, phoneNumber, middleName, firstName, ...rest } = this.form.value;
    const fullFirstName = middleName?.trim() ? `${firstName} ${middleName.trim()}` : firstName;
    this.patientService.createProfile({ ...rest, firstName: fullFirstName, phoneNumber: `${countryCode}${phoneNumber}` }).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: () => { this.loading = false; }
    });
  }
}
