import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboard } from '../api/reports'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import { useApi } from '../hooks/useApi'
import { currentMonth, formatMonth, formatMoney } from '../utils/format'

/** The home page: how much is due, collected and still pending for one month. */
export default function DashboardPage() {
  const [month, setMonth] = useState(currentMonth())

  return (
    <div>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h1 className="text-2xl font-semibold text-slate-900">Dashboard</h1>
        <div>
          <label htmlFor="dashboard-month" className="block text-xs font-medium text-slate-600">Month</label>
          <input id="dashboard-month" type="month" value={month} onChange={(e) => setMonth(e.target.value)}
            className="mt-1 rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none" />
        </div>
      </div>

      {month ? (
        <MonthSummary key={month} month={month} />
      ) : (
        <p className="mt-6 text-sm text-slate-600">Choose a month to see its totals.</p>
      )}
    </div>
  )
}

function MonthSummary({ month }) {
  const request = useCallback(() => getDashboard(month), [month])
  const { data, loading, error, reload } = useApi(request)

  if (loading) return <LoadingState label="Loading dashboard…" />
  if (error) return <div className="mt-6"><ErrorBanner message={error} onRetry={reload} /></div>

  const monthName = formatMonth(month)
  const hasDues = data.totalDue > 0
  const percentCollected = hasDues ? Math.round((data.collected / data.totalDue) * 100) : 0

  return (
    <div className="mt-6">
      <dl className="grid gap-4 sm:grid-cols-3">
        <Card label="Total due" amount={data.totalDue} />
        <Card label="Collected" amount={data.collected} tone="text-green-700" />
        <Card label="Pending" amount={data.pending} tone={data.pending > 0 ? 'text-red-700' : 'text-slate-900'} />
      </dl>

      {hasDues ? (
        <div className="mt-6 rounded-lg border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between text-sm">
            <span className="font-medium text-slate-700">{monthName}</span>
            <span className="text-slate-600">{percentCollected}% collected</span>
          </div>
          <div role="progressbar" aria-label="Share of the month's dues collected" aria-valuemin={0} aria-valuemax={100}
            aria-valuenow={percentCollected} className="mt-2 h-3 overflow-hidden rounded-full bg-slate-100">
            <div className="h-full rounded-full bg-green-500" style={{ width: `${percentCollected}%` }} />
          </div>

          {data.pending > 0 ? (
            <Link to={`/dues/pending?month=${month}`}
              className="mt-4 inline-block rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
              View pending dues for {monthName}
            </Link>
          ) : (
            <p className="mt-4 rounded-md bg-green-50 px-3 py-2 text-sm text-green-800">
              All dues for {monthName} have been collected.
            </p>
          )}
        </div>
      ) : (
        <div className="mt-6 rounded-lg border border-dashed border-slate-300 px-6 py-10 text-center">
          <p className="font-medium text-slate-800">No dues for {monthName}</p>
          <p className="mt-1 text-sm text-slate-500">Dues have not been generated for this month yet.</p>
          <Link to="/dues/generate" className="mt-4 inline-block rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
            Generate dues
          </Link>
        </div>
      )}
    </div>
  )
}

function Card({ label, amount, tone = 'text-slate-900' }) {
  return (
    <div className="rounded-lg border border-slate-200 bg-white px-5 py-4">
      <dt className="text-sm text-slate-500">{label}</dt>
      <dd className={`mt-1 text-2xl font-semibold tabular-nums ${tone}`}>{formatMoney(amount)}</dd>
    </div>
  )
}
