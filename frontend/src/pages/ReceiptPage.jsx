import { useCallback } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { getReceipt } from '../api/payments'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import StatusBadge from '../components/StatusBadge'
import { useApi } from '../hooks/useApi'
import { formatDate, formatMode, formatMoney, formatMonth } from '../utils/format'

/** /receipts/12. The numbers are as they were at this payment, so an old receipt stays correct after later payments. */
export default function ReceiptPage() {
  const { id } = useParams()
  const location = useLocation()
  const request = useCallback(() => getReceipt(id), [id])
  const { data: receipt, loading, error, reload } = useApi(request)

  if (loading) return <LoadingState label="Loading receipt…" />
  if (error) {
    return (
      <div className="space-y-3">
        <ErrorBanner message={error} onRetry={reload} />
        <Link to="/dues/pending" className="text-sm text-indigo-600 hover:underline">Back to pending dues</Link>
      </div>
    )
  }

  return (
    <div className="max-w-lg">
      {location.state?.justRecorded && (
        <div role="status" className="mb-4 rounded-md bg-green-50 px-4 py-2 text-sm text-green-700 print:hidden">
          Payment recorded.
        </div>
      )}

      <article className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm print:border-0 print:shadow-none">
        <header className="flex items-start justify-between border-b border-slate-200 pb-4">
          <div>
            <h1 className="text-xl font-semibold text-slate-900">Fee receipt</h1>
            <p className="mt-1 text-sm text-slate-500">Tuition Centre Fee Tracker</p>
          </div>
          <div className="text-right text-sm">
            <p className="font-semibold text-slate-900">{receipt.receiptNumber}</p>
            <p className="text-slate-500">{formatDate(receipt.paidOn)}</p>
          </div>
        </header>

        <dl className="mt-4 grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
          <div><dt className="text-slate-500">Student</dt><dd className="font-medium">{receipt.studentName}</dd></div>
          <div><dt className="text-slate-500">Batch</dt><dd className="font-medium">{receipt.batchName}</dd></div>
          <div><dt className="text-slate-500">Fee for</dt><dd className="font-medium">{formatMonth(receipt.month)}</dd></div>
          <div><dt className="text-slate-500">Payment mode</dt><dd className="font-medium">{formatMode(receipt.mode)}</dd></div>
        </dl>

        <div className="mt-5 rounded-lg bg-slate-50 px-4 py-3">
          <p className="text-sm text-slate-500">Amount paid</p>
          <p className="text-2xl font-semibold tabular-nums text-slate-900">{formatMoney(receipt.amountPaid)}</p>
        </div>

        <dl className="mt-4 space-y-2 text-sm">
          <div className="flex justify-between"><dt className="text-slate-500">Total due</dt><dd className="tabular-nums">{formatMoney(receipt.totalDue)}</dd></div>
          <div className="flex justify-between"><dt className="text-slate-500">Paid so far (including this payment)</dt><dd className="tabular-nums">{formatMoney(receipt.paidSoFar)}</dd></div>
          <div className="flex items-center justify-between border-t border-slate-200 pt-2">
            <dt className="font-medium text-slate-700">Balance remaining</dt>
            <dd className="flex items-center gap-2">
              <span className="font-semibold tabular-nums">{formatMoney(receipt.balanceRemaining)}</span>
              <StatusBadge status={receipt.status} />
            </dd>
          </div>
        </dl>
      </article>

      <div className="mt-4 flex gap-3 print:hidden">
        <button onClick={() => window.print()}
          className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
          Print receipt
        </button>
        <Link to="/dues/pending" className="rounded-md border border-slate-300 px-4 py-2 text-sm hover:bg-slate-100">
          Back to pending dues
        </Link>
      </div>
    </div>
  )
}
