const STYLES = {
  PENDING: 'bg-amber-100 text-amber-800',
  PARTIAL: 'bg-sky-100 text-sky-800',
  PAID: 'bg-green-100 text-green-700',
}

const LABELS = { PENDING: 'Pending', PARTIAL: 'Partial', PAID: 'Paid' }

/** The status of a due: nothing paid, part paid, or fully paid. */
export default function StatusBadge({ status }) {
  return (
    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${STYLES[status] ?? 'bg-slate-100 text-slate-700'}`}>
      {LABELS[status] ?? status}
    </span>
  )
}
