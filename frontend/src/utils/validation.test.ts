import { describe, expect, it } from 'vitest';
import {
  getPasswordChecks,
  validateImageFile,
  validateLogin,
  validatePropertyForm,
  validateRegister,
} from './validation';

describe('validation helpers', () => {
  it('validates login fields', () => {
    expect(validateLogin({ email: '', password: '' })).toEqual({
      email: 'Email is required',
      password: 'Password is required',
    });
    expect(validateLogin({ email: 'not-an-email', password: 'abc' })).toEqual({
      email: 'Email must be valid',
    });
    expect(
      validateLogin({ email: 'maya@example.com', password: 'StrongPass1' }),
    ).toEqual({});
  });

  it('enforces backend password complexity and register role limits', () => {
    expect(getPasswordChecks('weak')).toEqual({
      length: false,
      uppercase: false,
      lowercase: true,
      digit: false,
    });
    expect(getPasswordChecks('StrongPass1')).toEqual({
      length: true,
      uppercase: true,
      lowercase: true,
      digit: true,
    });

    const invalid = validateRegister({
      name: '',
      email: 'bad',
      password: 'weak',
      role: 'ADMIN' as 'TENANT',
    });
    expect(invalid.name).toBeTruthy();
    expect(invalid.email).toBeTruthy();
    expect(invalid.password).toBeTruthy();
    expect(invalid.role).toBeTruthy();
  });

  it('validates property decimals, bedrooms, and required fields', () => {
    const invalid = validatePropertyForm({
      title: '',
      description: '',
      city: '',
      address: '',
      type: 'APARTMENT',
      bedrooms: '-1',
      monthlyRent: '0',
      deposit: '12.345',
    });
    expect(invalid.payload).toBeNull();
    expect(invalid.errors.title).toBeTruthy();
    expect(invalid.errors.bedrooms).toBeTruthy();
    expect(invalid.errors.monthlyRent).toBeTruthy();
    expect(invalid.errors.deposit).toBeTruthy();

    const valid = validatePropertyForm({
      title: 'Garden Villa',
      description: 'Quiet 3 BHK with terrace.',
      city: 'Bengaluru',
      address: '12 Indiranagar 100ft Rd',
      type: 'VILLA',
      bedrooms: '3',
      monthlyRent: '45000.50',
      deposit: '0',
    });
    expect(valid.errors).toEqual({});
    expect(valid.payload).toEqual({
      title: 'Garden Villa',
      description: 'Quiet 3 BHK with terrace.',
      city: 'Bengaluru',
      address: '12 Indiranagar 100ft Rd',
      type: 'VILLA',
      bedrooms: 3,
      monthlyRent: 45000.5,
      deposit: 0,
    });
  });

  it('validates uploaded image MIME type and 5 MB limit', () => {
    const emptyFile = new File([], 'empty.png', { type: 'image/png' });
    expect(validateImageFile(emptyFile)).toBe('Selected file is empty.');

    const textFile = new File(['hello'], 'evil.jpg', { type: 'text/plain' });
    expect(validateImageFile(textFile)).toBe(
      'Only JPEG and PNG images are allowed.',
    );

    const bigFile = new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'big.png', {
      type: 'image/png',
    });
    expect(validateImageFile(bigFile)).toBe('Image exceeds the 5 MB limit.');

    const validPng = new File([new Uint8Array(32)], 'room.png', {
      type: 'image/png',
    });
    expect(validateImageFile(validPng)).toBeNull();
  });
});
