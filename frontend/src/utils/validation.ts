import {
  ALLOWED_IMAGE_TYPES,
  MAX_IMAGE_BYTES,
  PROPERTY_TYPES,
  type LoginRequest,
  type PropertyRequest,
  type PropertyType,
  type RegisterRole,
} from '../api/types';

// Exact match to backend RegisterRequest.java @Pattern
export const PASSWORD_RULE_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,72}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const MONEY_REGEX = /^\d{1,8}(\.\d{1,2})?$/;

export interface RegisterFormValues {
  name: string;
  email: string;
  password: string;
  role: RegisterRole;
}

export interface PropertyFormValues {
  title: string;
  description: string;
  city: string;
  address: string;
  type: PropertyType;
  bedrooms: string;
  monthlyRent: string;
  deposit: string;
}

export function getPasswordChecks(password: string) {
  return {
    length: password.length >= 8 && password.length <= 72,
    uppercase: /[A-Z]/.test(password),
    lowercase: /[a-z]/.test(password),
    digit: /\d/.test(password),
  };
}

export function validateLogin(values: LoginRequest): Record<string, string> {
  const errors: Record<string, string> = {};
  const email = values.email.trim();
  if (!email) {
    errors.email = 'Email is required';
  } else if (!EMAIL_REGEX.test(email)) {
    errors.email = 'Email must be valid';
  }
  if (!values.password) {
    errors.password = 'Password is required';
  }
  return errors;
}

export function validateRegister(
  values: RegisterFormValues,
): Record<string, string> {
  const errors: Record<string, string> = {};
  const name = values.name.trim();
  const email = values.email.trim();

  if (!name) {
    errors.name = 'Name is required';
  } else if (name.length > 100) {
    errors.name = 'Name must be at most 100 characters';
  }

  if (!email) {
    errors.email = 'Email is required';
  } else if (!EMAIL_REGEX.test(email)) {
    errors.email = 'Email must be valid';
  } else if (email.length > 255) {
    errors.email = 'Email must be at most 255 characters';
  }

  if (!values.password) {
    errors.password = 'Password is required';
  } else if (!PASSWORD_RULE_REGEX.test(values.password)) {
    errors.password =
      'Password must be 8-72 characters and include uppercase, lowercase, and a digit';
  }

  if (values.role !== 'TENANT' && values.role !== 'OWNER') {
    errors.role = 'Role must be TENANT or OWNER';
  }

  return errors;
}

export function validatePropertyForm(
  values: PropertyFormValues,
): { errors: Record<string, string>; payload: PropertyRequest | null } {
  const errors: Record<string, string> = {};

  const title = values.title.trim();
  const description = values.description.trim();
  const city = values.city.trim();
  const address = values.address.trim();

  if (!title) {
    errors.title = 'Title is required';
  } else if (title.length > 150) {
    errors.title = 'Title must be at most 150 characters';
  }

  if (!description) {
    errors.description = 'Description is required';
  } else if (description.length > 4000) {
    errors.description = 'Description must be at most 4000 characters';
  }

  if (!city) {
    errors.city = 'City is required';
  } else if (city.length > 100) {
    errors.city = 'City must be at most 100 characters';
  }

  if (!address) {
    errors.address = 'Address is required';
  } else if (address.length > 255) {
    errors.address = 'Address must be at most 255 characters';
  }

  if (!PROPERTY_TYPES.includes(values.type)) {
    errors.type = 'Select a valid property type';
  }

  const bedroomsTrimmed = values.bedrooms.trim();
  const bedroomsNum = Number(bedroomsTrimmed);
  if (
    bedroomsTrimmed === '' ||
    !Number.isInteger(bedroomsNum) ||
    bedroomsNum < 0
  ) {
    errors.bedrooms = 'Bedrooms must be a non-negative whole number';
  }

  const rentTrimmed = values.monthlyRent.trim();
  const rentNum = Number(rentTrimmed);
  if (!rentTrimmed) {
    errors.monthlyRent = 'Monthly rent is required';
  } else if (!MONEY_REGEX.test(rentTrimmed) || rentNum <= 0) {
    errors.monthlyRent =
      'Enter an amount greater than 0 (up to 8 digits and 2 decimals)';
  }

  const depositTrimmed = values.deposit.trim();
  const depositNum = Number(depositTrimmed);
  if (depositTrimmed === '') {
    errors.deposit = 'Deposit is required';
  } else if (!MONEY_REGEX.test(depositTrimmed) || depositNum < 0) {
    errors.deposit =
      'Enter a non-negative amount (up to 8 digits and 2 decimals)';
  }

  if (Object.keys(errors).length > 0) {
    return { errors, payload: null };
  }

  return {
    errors,
    payload: {
      title,
      description,
      city,
      address,
      type: values.type,
      bedrooms: bedroomsNum,
      monthlyRent: rentNum,
      deposit: depositNum,
    },
  };
}

export function validateImageFile(file: File): string | null {
  if (file.size <= 0) {
    return 'Selected file is empty.';
  }
  if (file.size > MAX_IMAGE_BYTES) {
    return 'Image exceeds the 5 MB limit.';
  }
  if (
    !(ALLOWED_IMAGE_TYPES as readonly string[]).includes(file.type)
  ) {
    return 'Only JPEG and PNG images are allowed.';
  }
  return null;
}
