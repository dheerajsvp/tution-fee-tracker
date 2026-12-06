import { useCallback, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { getErrorMessage } from '../api/errors'
import { getDue, recordPayment } from '../api/payments'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import StatusBadge from '../components/StatusBadge'
import TextField from '../components/TextField'
import { useApi } from '../hooks/useApi'
import { PAYMENT_MODES, formatDate, formatMoney, formatMonth, today } from '../utils/format'

/** Opened from a row of the Pending dues list: /payments/new?dueId=5 */
export default function RecordPaymentPage() {
  const [searchParams] = useSearchParams()
  const dueId = searchParams.get('dueId')

  if (!dueId) {
    return (
      <EmptyState title="Choose a due first" message="Open the Pending dues list and press Record payment on a row.">
        <Link to="/dues/pending" className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
          Go to pending dues
        </Link>
      </EmptyState>
    )
  }
  return <PaymentForm key={dueId} dueId={dueId} />
}

/** Checks the form before it is sent. The server checks again, and it is the one that decides about overpayment. */
function validate(values, outstanding) {
  const errors = {}
  const amount = values.amount.trim()
  if (!amount) errors.amount = 'Amount is required'
  else if (!/^\d+(\.\d{1,2})?$/.test(amount)) errors.amount = 'Enter an amount with at most 2 decimals'
  else if (Number(amount) <= 0) errors.amount = 'Amount must be greater than 0'
  else if (Number(amount) > outstanding) errors.amount = `Amount cannot be more than the outstanding ${formatMoney(outstanding)}`

  if (!values.paidOn) errors.paidOn = 'Payment date is required'
  else if (values.paidOn > today()) errors.paidOn = 'Payment date cannot be in the future'
  return errors
}

function PaymentForm({ dueId }) {
  const navigate = useNavigate()
  const request = useCallback(() => getDue(dueId), [dueId])
  const { data: due, loading, error, reload } = useApi(request)

  const [values, setValues] = useState({ amount: '', paidOn: today(), mode: 'CASH' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [saving, setSaving] = useState(false)

  function setField(field, value) {
    setValues((previous) => ({ ...previous, [field]: value }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const errors = validate(values, due.outstanding)
    setFieldErrors(errors)
    setServerError('')
    if (Object.keys(errors).length > 0) return

    setSaving(true)
    try {
      const payment = await recordPayment({
        dueId: due.dueId,
        amount: Number(values.amount),
        paidOn: values.paidOn,
        mode: values.mode,
      })
      navigate(`/receipts/${payment.id}`, { replace: true, state: { justRecorded: true } })
    } catch (err) {
      setServerError(getErrorMessage(err))
      setSaving(false)
      reload()   // show the up-to-date balance, in case it changed (for example a payment made elsewhere)
    }
  }

  if (loading) return <LoadingState label="Loading due…" />
  if (error) {
    return (
      <div className="space-y-3">
        <ErrorBanner message={error} onRetry={reload} />
        <Link to="/dues/pending" className="text-sm text-indigo-600 hover:underline">Back to pending dues</Link>
      </div>
    )
  }

  const fullyPaid = due.outstanding <= 0

  return (
    <div className="max-w-xl">
      <Link to="/dues/pending" className="text-sm text-indigo-600 hover:underline">← Pending dues</Link>
      <h1 className="mt-2 text-2xl font-semibold text-slate-900">Record payment</h1>

      <dl className="mt-5 grid grid-cols-2 gap-x-6 gap-y-3 rounded-lg border border-slate-200 bg-white p-5 text-sm">
        <div><dt className="text-slate-500">Student</dt><dd className="font-medium">{due.studentName}</dd></div>
        <div><dt className="text-slate-500">Batch</dt><dd className="font-medium">{due.batchName}</dd></div>
        <div><dt className="text-slate-500">Month</dt><dd className="font-medium">{formatMonth(due.month)}</dd></div>
        <div>
          <dt className="text-slate-500">Due date</dt>
          <dd className="font-medium">
            {formatDate(due.dueDate)}
            {due.overdue && <span className="ml-2 rounded-full bg-red-600 px-2 py-0.5 text-xs font-medium text-white">Overdue</span>}
          </dd>
        </div>
        <div><dt className="text-slate-500">Due amount</dt><dd className="font-medium tabular-nums">{formatMoney(due.dueAmount)}</dd></div>
        <div><dt className="text-slate-500">Paid so far</dt><dd className="font-medium tabular-nums">{formatMoney(due.paid)}</dd></div>
        <div className="col-span-2 flex items-center justify-between border-t border-slate-100 pt-3">
          <div>
            <dt className="text-slate-500">Outstanding</dt>
            <dd className="text-xl font-semibold tabular-nums text-slate-900">{formatMoney(due.outstanding)}</dd>
          </div>
          <StatusBadge status={due.status} />
        </div>
      </dl>

      {fullyPaid ? (
        <div role="status" className="mt-5 rounded-md bg-green-50 px-4 py-3 text-sm text-green-800">
          This due is fully paid. There is nothing left to record.
        </div>
      ) : (
        <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4 rounded-lg border border-slate-200 bg-white p-5">
          {serverError && (
            <div role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{serverError}</div>
          )}

          <div>
            <TextField id="amount" label="Amount (₹)" inputMode="decimal" autoFocus value={values.amount}
              onChange={(e) => setField('amount', e.target.value)} error={fieldErrors.amount}
              hint="Partial payments are fine: you can pay the rest later." />
            <button type="button" onClick={() => setField('amount', due.outstanding.toFixed(2))}
              className="mt-2 text-xs text-indigo-600 hover:underline">
              Pay the full balance ({formatMoney(due.outstanding)})
            </button>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <TextField id="paid-on" label="Payment date" type="date" max={today()} value={values.paidOn}
              onChange={(e) => setField('paidOn', e.target.value)} error={fieldErrors.paidOn} />
            <div>
              <label htmlFor="mode" className="block text-sm font-medium text-slate-700">Payment mode</label>
              <select id="mode" value={values.mode} onChange={(e) => setField('mode', e.target.value)}
                className="mt-1 w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none">
                {PAYMENT_MODES.map((mode) => <option key={mode.value} value={mode.value}>{mode.label}</option>)}
              </select>
            </div>
          </div>

          <div className="flex justify-end">
            <button type="submit" disabled={saving}
              className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60">
              {saving ? 'Recording…' : 'Record payment'}
            </button>
          </div>
        </form>
      )}
    </div>
  )
}
