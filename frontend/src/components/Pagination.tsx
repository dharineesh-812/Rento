interface PaginationProps {
  page: number;
  totalPages: number;
  totalElements: number;
  itemLabel?: string;
  onPageChange: (nextPage: number) => void;
  disabled?: boolean;
}

export function Pagination({
  page,
  totalPages,
  totalElements,
  itemLabel = 'listings',
  onPageChange,
  disabled = false,
}: PaginationProps) {
  if (totalPages <= 1 && totalElements === 0) {
    return null;
  }

  const safeTotalPages = Math.max(1, totalPages);
  const canPrev = page > 0 && !disabled;
  const canNext = page + 1 < safeTotalPages && !disabled;

  return (
    <nav className="pagination" aria-label="Pagination">
      <p className="muted small">
        Page <strong>{page + 1}</strong> of <strong>{safeTotalPages}</strong>{' '}
        &middot; {totalElements} {itemLabel}
      </p>

      <div className="pagination__actions">
        <button
          type="button"
          className="btn btn--secondary btn--sm"
          onClick={() => onPageChange(page - 1)}
          disabled={!canPrev}
        >
          Previous
        </button>
        <button
          type="button"
          className="btn btn--secondary btn--sm"
          onClick={() => onPageChange(page + 1)}
          disabled={!canNext}
        >
          Next
        </button>
      </div>
    </nav>
  );
}
