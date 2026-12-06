import { useCallback } from 'react'
import { Link, useParams } from 'react-router-dom'
import { getFeeHistory } from '../api/students'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import StatusBadge from '../components/StatusBadge'
import { useApi } from '../hooks/useApi'
import { formatDate, formatMode, formatMoney, formatMonth } from '../utils/format'

/** /students/3/history: one student's dues month by month, with the payments made against each. */
export default function FeeHistoryPage() {
  const { id } = useParams()
  const request = useCallback(() => getFeeHistory(id), [id])
  const { data: history, loading, error, reload } = useApi(request)

  return (
    <div>
      <Link to="/students" className="text-sm text-brand-600 hover:underline">← Students</Link>

      {loading && <LoadingState label="Loading fee history…" />}
      {!loading && error && <div className="mt-4"><ErrorBanner message={error} onRetry={reload} /></div>}
      {!loading && !error && (
        <>
          <div className="mt-2 flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-semibold tracking-tight text-stone-900">Fee history: {history.studentName}</h1>
            {!history.active && (
              <span className="rounded-full bg-stone-200 px-2 py-0.5 text-xs font-medium text-stone-600">Inactive</span>
            )}
          </div>

          <dl className="mt-5 grid gap-3 sm:grid-cols-3">
            <Total label="Total due" amount={history.totalDue} />
            <Total label="Total paid" amount={history.totalPaid} />
            <Total label="Outstanding" amount={history.totalOutstanding} highlight={history.totalOutstanding > 0} />
          </dl>

          <div className="mt-6 space-y-4">
            {history.dues.length === 0 && (
              <EmptyState title="No dues yet" message="Nothing has been billed to this student. Generate dues for a month to start their history." />
            )}
            {history.dues.map((due) => <DueBlock key={due.dueId} due={due} />)}
          </div>
        </>
      )}
    </div>
  )
}

function Total({ label, amount, highlight = false }) {
  return (
    <div className="rounded-lg border border-stone-200 bg-white px-4 py-3">
      <dt className="text-sm text-stone-500">{label}</dt>
      <dd className={`text-xl font-semibold tabular-nums ${highlight ? 'text-red-700' : 'text-stone-900'}`}>
        {formatMoney(amount)}
      </dd>
    </div>
  )
}

/** One due (a batch in a month): its balance, then the payments made towards it. */
function DueBlock({ due }) {
  return (
    <section aria-label={`${formatMonth(due.month)} ${due.batchName}`}
      className={`rounded-lg border bg-white ${due.overdue ? 'border-red-200' : 'border-stone-200'}`}>
      <div className={`flex flex-wrap items-start justify-between gap-3 px-4 py-3 ${due.overdue ? 'bg-red-50/60' : ''}`}>
        <div>
          <h2 className="font-semibold text-stone-900">{formatMonth(due.month)} · {due.batchName}</h2>
          <p className="mt-0.5 text-xs text-stone-500">
            Due by {formatDate(due.dueDate)}
            {due.overdue && <span className="ml-2 rounded-full bg-red-50 px-2 py-0.5 font-medium text-red-700 ring-1 ring-inset ring-red-200">Overdue</span>}
          </p>
        </div>
        <div className="flex items-center gap-4 text-sm">
          <Amount label="Due" value={due.amount} />
          <Amount label="Paid" value={due.paid} />
          <Amount label="Outstanding" value={due.outstanding} strong={due.outstanding > 0} />
          <StatusBadge status={due.status} />
        </div>
      </div>

      <div className="border-t border-stone-100 px-4 py-3">
        {due.payments.length === 0 ? (
          <p className="text-sm text-stone-500">No payments yet.</p>
        ) : (
          <table className="w-full text-left text-sm">
            <caption className="sr-only">Payments for {formatMonth(due.month)} {due.batchName}</caption>
            <thead className="text-xs text-stone-500">
              <tr>
                <th scope="col" className="py-1 font-medium">Receipt</th>
                <th scope="col" className="py-1 font-medium">Date</th>
                <th scope="col" className="py-1 font-medium">Mode</th>
                <th scope="col" className="py-1 text-right font-medium">Amount</th>
              </tr>
            </thead>
            <tbody>
              {due.payments.map((payment) => (
                <tr key={payment.paymentId} className="border-t border-stone-50">
                  <td className="py-1.5">
                    <Link to={`/receipts/${payment.paymentId}`} className="text-brand-600 hover:underline">
                      {payment.receiptNumber}
                    </Link>
                  </td>
                  <td className="py-1.5">{formatDate(payment.paidOn)}</td>
                  <td className="py-1.5">{formatMode(payment.mode)}</td>
                  <td className="py-1.5 text-right tabular-nums">{formatMoney(payment.amount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {due.outstanding > 0 && (
          <div className="mt-3">
            <Link to={`/payments/new?dueId=${due.dueId}`}
              className="rounded-md border border-brand-200 px-3 py-1.5 text-sm text-brand-700 hover:bg-brand-50">
              Record payment
            </Link>
          </div>
        )}
      </div>
    </section>
  )
}

function Amount({ label, value, strong = false }) {
  return (
    <div className="text-right">
      <div className="text-xs text-stone-500">{label}</div>
      <div className={`tabular-nums ${strong ? 'font-semibold text-stone-900' : ''}`}>{formatMoney(value)}</div>
    </div>
  )
}
