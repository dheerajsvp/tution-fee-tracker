import { useCallback } from 'react'
import { Link } from 'react-router-dom'
import { getDashboardByBatch } from '../api/reports'
import { useApi } from '../hooks/useApi'
import { formatMoney } from '../utils/format'
import ErrorBanner from './ErrorBanner'

/**
 * "Fees by batch" for one month: a bar per batch, green for the part collected and red for the part still pending.
 * The bars are plain divs (no chart library). The server already sends the batches that owe the most first.
 */
export default function BatchBreakdown({ month }) {
  const request = useCallback(() => getDashboardByBatch(month), [month])
  const { data, loading, error, reload } = useApi(request)

  return (
    <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm" aria-labelledby="batch-breakdown-title">
      <h2 id="batch-breakdown-title" className="text-sm font-semibold text-slate-800">Fees by batch</h2>

      {loading && <p className="mt-3 text-sm text-slate-500">Loading batches…</p>}
      {error && <div className="mt-3"><ErrorBanner message={error} onRetry={reload} /></div>}
      {data && data.length === 0 && <p className="mt-3 text-sm text-slate-500">No batch has dues this month.</p>}
      {data && data.length > 0 && (
        <ul className="mt-4 space-y-4">
          {data.map((batch) => <BatchBar key={batch.batchId} batch={batch} month={month} />)}
        </ul>
      )}
    </section>
  )
}

function BatchBar({ batch, month }) {
  const owes = batch.pending > 0
  const percentCollected = batch.totalDue > 0 ? Math.round((batch.collected / batch.totalDue) * 100) : 0

  return (
    <li>
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 text-sm">
        {owes ? (
          <Link to={`/dues/pending?month=${month}&batchId=${batch.batchId}`}
            className="font-medium text-slate-800 hover:text-brand-700 hover:underline">
            {batch.batchName}
          </Link>
        ) : (
          <span className="font-medium text-slate-800">{batch.batchName}</span>
        )}
        <span className="text-slate-500">
          {owes
            ? <><span className="font-medium text-red-700">{formatMoney(batch.pending)} pending</span> of {formatMoney(batch.totalDue)}</>
            : <span className="font-medium text-green-700">Fully paid · {formatMoney(batch.totalDue)}</span>}
        </span>
      </div>
      <div role="progressbar" aria-label={`${batch.batchName}: share collected`} aria-valuemin={0} aria-valuemax={100}
        aria-valuenow={percentCollected} className="mt-1.5 h-2.5 overflow-hidden rounded-full bg-red-100">
        <div className="h-full rounded-full bg-green-500" style={{ width: `${percentCollected}%` }} />
      </div>
      <p className="mt-1 text-xs text-slate-500">{percentCollected}% collected ({formatMoney(batch.collected)})</p>
    </li>
  )
}
