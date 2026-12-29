import type { PropertyStatus, UserRole, UserStatus } from '../api/types';
import { formatPropertyStatus } from '../utils/format';

export function PropertyStatusBadge({ status }: { status: PropertyStatus }) {
  return (
    <span className={`badge badge--${status.toLowerCase()}`}>
      <span className="badge__dot" aria-hidden="true" />
      {formatPropertyStatus(status)}
    </span>
  );
}

export function RoleBadge({ role }: { role: UserRole }) {
  return <span className="badge badge--role">{role}</span>;
}

export function UserStatusBadge({ status }: { status: UserStatus }) {
  const tone = status === 'ACTIVE' ? 'published' : 'rejected';
  return (
    <span className={`badge badge--${tone}`}>
      <span className="badge__dot" aria-hidden="true" />
      {status}
    </span>
  );
}
