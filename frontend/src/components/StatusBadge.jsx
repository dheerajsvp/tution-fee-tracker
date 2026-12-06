const STYLES = {
  PENDING: 'bg-amber-50 text-amber-700 ring-amber-200',
  PARTIAL: 'bg-brand-50 text-brand-700 ring-brand-200',
  PAID: 'bg-green-50 text-green-700 ring-green-200',
}

const LABELS = { PENDING: 'Pending', PARTIAL: 'Partial', PAID: 'Paid' }

/** The status of a due: nothing paid, part paid, or fully paid. */
export default function StatusBadge({ status }) {
  return (
    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${STYLES[status] ?? 'bg-stone-100 text-stone-700 ring-stone-200'}`}>
      {LABELS[status] ?? status}
    </span>
  )
}
