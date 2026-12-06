/** Previous / Next controls for a paged list. `page` starts at 0, like the backend. */
export default function Pagination({ page, totalPages, totalElements, onPageChange }) {
  if (totalElements === 0) return null
  const buttonClass = 'rounded border border-stone-300 px-3 py-1 text-sm hover:bg-stone-100 disabled:cursor-not-allowed disabled:opacity-40'

  return (
    <nav aria-label="Pagination" className="mt-4 flex items-center justify-between text-sm text-stone-600">
      <span>
        Page {page + 1} of {Math.max(totalPages, 1)} · {totalElements} {totalElements === 1 ? 'item' : 'items'}
      </span>
      <div className="flex gap-2">
        <button className={buttonClass} disabled={page === 0} onClick={() => onPageChange(page - 1)}>Previous</button>
        <button className={buttonClass} disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)}>Next</button>
      </div>
    </nav>
  )
}
