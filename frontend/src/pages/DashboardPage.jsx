import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboard, getMonthsWithDues } from '../api/reports'
import BatchBreakdown from '../components/BatchBreakdown'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import { CheckCircleIcon, ClockIcon, ReceiptIcon } from '../components/icons'
import { useApi } from '../hooks/useApi'
import { currentMonth, formatMonth, formatMoney } from '../utils/format'

const MAX_MONTH_SHORTCUTS = 6

/** The home page: how much is due, collected and still pending for one month. */
export default function DashboardPage() {
  // null means "the user has not picked a month yet"
  const [chosenMonth, setChosenMonth] = useState(null)

  const loadMonths = useCallback(() => getMonthsWithDues(), [])
  const months = useApi(loadMonths)
  const monthsWithDues = months.data ?? []   // if this request fails we simply fall back to the current month

  // Until the user picks one, open on the newest month that has dues (or on this month if nothing has been generated yet)
  const month = chosenMonth ?? monthsWithDues[0] ?? currentMonth()
  const waitingForDefaultMonth = chosenMonth === null && months.loading

  return (
    <div>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-stone-900">Dashboard</h1>
          <p className="mt-1 text-sm text-stone-500">How much is due, collected and still pending, month by month.</p>
        </div>
        <div>
          <label htmlFor="dashboard-month" className="block text-xs font-medium text-stone-600">Month</label>
          <input id="dashboard-month" type="month" value={month} onChange={(e) => setChosenMonth(e.target.value)}
            className="mt-1 rounded-md border border-stone-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-200 focus:outline-none" />
        </div>
      </div>

      {monthsWithDues.length > 0 && (
        <div className="mt-4 flex flex-wrap items-center gap-2" aria-label="Months with dues">
          <span className="text-xs text-stone-500">Months with dues:</span>
          {monthsWithDues.slice(0, MAX_MONTH_SHORTCUTS).map((shortcut) => (
            <button key={shortcut} onClick={() => setChosenMonth(shortcut)} aria-pressed={shortcut === month}
              className={`rounded-full border px-3 py-1 text-xs font-medium transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-brand-300 ${
                shortcut === month
                  ? 'border-brand-600 bg-brand-600 text-white'
                  : 'border-stone-300 bg-white text-stone-600 hover:bg-stone-100'}`}>
              {formatMonth(shortcut)}
            </button>
          ))}
        </div>
      )}

      {waitingForDefaultMonth && <LoadingState label="Loading dashboard…" />}
      {!waitingForDefaultMonth && month && <MonthSummary key={month} month={month} />}
      {!waitingForDefaultMonth && !month && <p className="mt-6 text-sm text-stone-600">Choose a month to see its totals.</p>}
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
        <Card label="Total due" amount={data.totalDue} icon={ReceiptIcon} />
        <Card label="Collected" amount={data.collected} tone="text-green-700" icon={CheckCircleIcon} />
        <Card label="Pending" amount={data.pending} tone={data.pending > 0 ? 'text-red-700' : 'text-stone-900'} icon={ClockIcon} />
      </dl>

      {hasDues ? (
        <div className="mt-6 rounded-lg border border-stone-200 bg-white p-6">
          <div className="flex items-center justify-between text-sm">
            <span className="font-medium text-stone-700">{monthName}</span>
            <span className="text-stone-600">{percentCollected}% collected</span>
          </div>
          <div role="progressbar" aria-label="Share of the month's dues collected" aria-valuemin={0} aria-valuemax={100}
            aria-valuenow={percentCollected} className="mt-2 h-3 overflow-hidden rounded-full bg-stone-100">
            <div className="h-full rounded-full bg-green-600" style={{ width: `${percentCollected}%` }} />
          </div>

          {data.pending > 0 ? (
            <Link to={`/dues/pending?month=${month}`} className="btn-primary mt-4">
              View pending dues for {monthName}
            </Link>
          ) : (
            <p className="mt-4 rounded-md bg-green-50 px-3 py-2 text-sm text-green-800">
              All dues for {monthName} have been collected.
            </p>
          )}
        </div>
      ) : (
        <div className="mt-6 rounded-lg border border-dashed border-stone-300 bg-white px-6 py-10 text-center">
          <p className="font-medium text-stone-800">No dues for {monthName}</p>
          <p className="mt-1 text-sm text-stone-500">Dues have not been generated for this month yet.</p>
          <Link to="/dues/generate" className="btn-primary mt-4">Generate dues</Link>
        </div>
      )}

      {hasDues && <BatchBreakdown month={month} />}
    </div>
  )
}

/** One flat number card: a quiet icon, a small label and a large figure. Colour is only used on the figure when it means something. */
function Card({ label, amount, icon: CardIcon, tone = 'text-stone-900' }) {
  return (
    <div className="flex items-start justify-between rounded-lg border border-stone-200 bg-white p-6">
      <div>
        <dt className="text-sm text-stone-500">{label}</dt>
        <dd className={`mt-2 text-3xl font-semibold tracking-tight tabular-nums ${tone}`}>{formatMoney(amount)}</dd>
      </div>
      <span className="text-stone-400"><CardIcon className="h-5 w-5" /></span>
    </div>
  )
}
