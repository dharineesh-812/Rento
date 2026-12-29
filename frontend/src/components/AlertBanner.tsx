import type { ReactNode } from 'react';

interface AlertBannerProps {
  tone: 'error' | 'success' | 'warning' | 'info';
  title?: string;
  code?: string;
  children: ReactNode;
}

export function AlertBanner({ tone, title, code, children }: AlertBannerProps) {
  const role = tone === 'error' ? 'alert' : 'status';

  return (
    <div className={`alert alert--${tone}`} role={role}>
      {(title || code) && (
        <div className="alert__header">
          {title && <strong>{title}</strong>}
          {code && <code className="alert__code">{code}</code>}
        </div>
      )}
      <div className="alert__body">{children}</div>
    </div>
  );
}
