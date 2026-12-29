import { useState, type FormEvent } from 'react';
import {
  PROPERTY_TYPES,
  type PropertyRequest,
  type PropertyResponse,
  type PropertyType,
} from '../api/types';
import { formatPropertyType } from '../utils/format';
import {
  validatePropertyForm,
  type PropertyFormValues,
} from '../utils/validation';
import { AlertBanner } from './AlertBanner';

interface PropertyFormProps {
  initial?: PropertyResponse;
  submitLabel: string;
  isSubmitting: boolean;
  disabled?: boolean;
  serverError?: { code?: string; message: string } | null;
  serverFieldErrors?: Record<string, string>;
  onSubmit: (payload: PropertyRequest) => Promise<void>;
}

function toInitialValues(initial?: PropertyResponse): PropertyFormValues {
  if (!initial) {
    return {
      title: '',
      description: '',
      city: '',
      address: '',
      type: 'APARTMENT',
      bedrooms: '2',
      monthlyRent: '',
      deposit: '',
    };
  }
  return {
    title: initial.title,
    description: initial.description,
    city: initial.city,
    address: initial.address,
    type: initial.type,
    bedrooms: String(initial.bedrooms),
    monthlyRent: String(initial.monthlyRent),
    deposit: String(initial.deposit),
  };
}

export function PropertyForm({
  initial,
  submitLabel,
  isSubmitting,
  disabled = false,
  serverError,
  serverFieldErrors = {},
  onSubmit,
}: PropertyFormProps) {
  const [values, setValues] = useState<PropertyFormValues>(() =>
    toInitialValues(initial),
  );
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  const mergedErrors = { ...serverFieldErrors, ...clientErrors };
  const isDisabled = disabled || isSubmitting;

  function updateField<K extends keyof PropertyFormValues>(
    field: K,
    nextValue: PropertyFormValues[K],
  ) {
    setValues((prev) => ({ ...prev, [field]: nextValue }));
    setClientErrors((prev) => {
      if (!(field in prev)) return prev;
      const copy = { ...prev };
      delete copy[field];
      return copy;
    });
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isDisabled) return;

    const { errors, payload } = validatePropertyForm(values);
    setClientErrors(errors);
    if (!payload) return;

    await onSubmit(payload);
  }

  return (
    <form className="form-stack" onSubmit={(e) => void handleSubmit(e)} noValidate>
      {serverError && (
        <AlertBanner tone="error" title="Could not save listing" code={serverError.code}>
          {serverError.message}
        </AlertBanner>
      )}

      <div className="field">
        <label htmlFor="prop-title">Title</label>
        <input
          id="prop-title"
          name="title"
          type="text"
          maxLength={150}
          placeholder="e.g. Sunlit 2 BHK near Indiranagar Metro"
          value={values.title}
          onChange={(e) => updateField('title', e.target.value)}
          disabled={isDisabled}
          aria-invalid={Boolean(mergedErrors.title)}
          aria-describedby={mergedErrors.title ? 'prop-title-err' : undefined}
        />
        {mergedErrors.title && (
          <p id="prop-title-err" className="field__error">
            {mergedErrors.title}
          </p>
        )}
      </div>

      <div className="field">
        <label htmlFor="prop-description">Description</label>
        <textarea
          id="prop-description"
          name="description"
          rows={5}
          maxLength={4000}
          placeholder="Describe layout, natural light, neighborhood highlights, and included amenities."
          value={values.description}
          onChange={(e) => updateField('description', e.target.value)}
          disabled={isDisabled}
          aria-invalid={Boolean(mergedErrors.description)}
          aria-describedby={
            mergedErrors.description ? 'prop-description-err' : 'prop-description-help'
          }
        />
        <p id="prop-description-help" className="field__hint">
          {values.description.length} / 4000 characters
        </p>
        {mergedErrors.description && (
          <p id="prop-description-err" className="field__error">
            {mergedErrors.description}
          </p>
        )}
      </div>

      <div className="form-grid-2">
        <div className="field">
          <label htmlFor="prop-city">City</label>
          <input
            id="prop-city"
            name="city"
            type="text"
            maxLength={100}
            placeholder="e.g. Bengaluru"
            value={values.city}
            onChange={(e) => updateField('city', e.target.value)}
            disabled={isDisabled}
            aria-invalid={Boolean(mergedErrors.city)}
            aria-describedby={mergedErrors.city ? 'prop-city-err' : undefined}
          />
          {mergedErrors.city && (
            <p id="prop-city-err" className="field__error">
              {mergedErrors.city}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="prop-type">Property type</label>
          <select
            id="prop-type"
            name="type"
            value={values.type}
            onChange={(e) =>
              updateField('type', e.target.value as PropertyType)
            }
            disabled={isDisabled}
            aria-invalid={Boolean(mergedErrors.type)}
            aria-describedby={mergedErrors.type ? 'prop-type-err' : undefined}
          >
            {PROPERTY_TYPES.map((t) => (
              <option key={t} value={t}>
                {formatPropertyType(t)}
              </option>
            ))}
          </select>
          {mergedErrors.type && (
            <p id="prop-type-err" className="field__error">
              {mergedErrors.type}
            </p>
          )}
        </div>
      </div>

      <div className="field">
        <label htmlFor="prop-address">Address</label>
        <input
          id="prop-address"
          name="address"
          type="text"
          maxLength={255}
          placeholder="Street address and locality"
          value={values.address}
          onChange={(e) => updateField('address', e.target.value)}
          disabled={isDisabled}
          aria-invalid={Boolean(mergedErrors.address)}
          aria-describedby={
            mergedErrors.address ? 'prop-address-err' : undefined
          }
        />
        {mergedErrors.address && (
          <p id="prop-address-err" className="field__error">
            {mergedErrors.address}
          </p>
        )}
      </div>

      <div className="form-grid-3">
        <div className="field">
          <label htmlFor="prop-bedrooms">Bedrooms</label>
          <input
            id="prop-bedrooms"
            name="bedrooms"
            type="number"
            min={0}
            step={1}
            value={values.bedrooms}
            onChange={(e) => updateField('bedrooms', e.target.value)}
            disabled={isDisabled}
            aria-invalid={Boolean(mergedErrors.bedrooms)}
            aria-describedby={
              mergedErrors.bedrooms ? 'prop-bedrooms-err' : undefined
            }
          />
          {mergedErrors.bedrooms && (
            <p id="prop-bedrooms-err" className="field__error">
              {mergedErrors.bedrooms}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="prop-rent">Monthly rent (INR)</label>
          <input
            id="prop-rent"
            name="monthlyRent"
            type="text"
            inputMode="decimal"
            placeholder="25000.00"
            value={values.monthlyRent}
            onChange={(e) => updateField('monthlyRent', e.target.value)}
            disabled={isDisabled}
            aria-invalid={Boolean(mergedErrors.monthlyRent)}
            aria-describedby={
              mergedErrors.monthlyRent ? 'prop-rent-err' : undefined
            }
          />
          {mergedErrors.monthlyRent && (
            <p id="prop-rent-err" className="field__error">
              {mergedErrors.monthlyRent}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="prop-deposit">Deposit (INR)</label>
          <input
            id="prop-deposit"
            name="deposit"
            type="text"
            inputMode="decimal"
            placeholder="50000.00"
            value={values.deposit}
            onChange={(e) => updateField('deposit', e.target.value)}
            disabled={isDisabled}
            aria-invalid={Boolean(mergedErrors.deposit)}
            aria-describedby={
              mergedErrors.deposit ? 'prop-deposit-err' : undefined
            }
          />
          {mergedErrors.deposit && (
            <p id="prop-deposit-err" className="field__error">
              {mergedErrors.deposit}
            </p>
          )}
        </div>
      </div>

      <div className="form-actions">
        <button
          type="submit"
          className="btn btn--primary"
          disabled={isDisabled}
        >
          {isSubmitting ? 'Saving…' : submitLabel}
        </button>
      </div>
    </form>
  );
}
