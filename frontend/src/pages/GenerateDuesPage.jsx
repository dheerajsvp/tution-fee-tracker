import { useState } from 'react'
import { generateDues } from '../api/dues'
import { getErrorMessage } from '../api/errors'
import { currentMonth, formatMonth } from '../utils/format'

/** Turns the backend's { created, skipped } into a sentence a centre owner understands. */
function describeResult({ month, created, skipped }) {
  const monthName = formatMonth(month)
  if (created === 0 && skipped === 0) {
    return { tone: 'neutral', text: `No dues to generate for ${monthName}: there are no active students in active batches.` }
  }
  if (created === 0) {
    return {
      tone: 'neutral',
      text: `Nothing new for ${monthName}: all ${skipped} dues already exist (or belong to free batches). No duplicates were created.`,
    }
  }
  const skippedText = skipped > 0 ? ` ${skipped} already existed or belong to free batches, so they were skipped.` : ''
  return { tone: 'success', text: `Created ${created} new ${created === 1 ? 'due' : 'dues'} for ${monthName}.${skippedText}` }
}

export default function GenerateDuesPage() {
  const [month, setMonth] = useState(currentMonth())
  const [monthError, setMonthError] = useState('')
  const [serverError, setServerError] = useState('')
  const [result, setResult] = useState(null)   // { month, created, skipped } from the last run
  const [generating, setGenerating] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setServerError('')
    setResult(null)
    if (!month) {
      setMonthError('Choose a month')
      return
    }
    setMonthError('')

    setGenerating(true)
    try {
      const { created, skipped } = await generateDues(month)
      setResult({ month, created, skipped })
    } catch (error) {
      setServerError(getErrorMessage(error))
    } finally {
      setGenerating(false)
    }
  }

  const outcome = result && describeResult(result)

  return (
    <div className="max-w-xl">
      <h1 className="text-2xl font-semibold text-slate-900">Generate dues</h1>
      <p className="mt-2 text-sm text-slate-600">
        Creates one due for every <strong>active student</strong> in every <strong>active batch</strong> for the chosen month,
        using the batch's current monthly fee. It is safe to run again: a due that already exists is never created twice.
      </p>

      <form onSubmit={handleSubmit} noValidate className="mt-6 rounded-lg border border-slate-200 bg-white p-5">
        <label htmlFor="month" className="block text-sm font-medium text-slate-700">Month</label>
        <div className="mt-1 flex flex-wrap items-start gap-3">
          <div>
            <input id="month" type="month" value={month} onChange={(e) => setMonth(e.target.value)}
              aria-invalid={Boolean(monthError)} aria-describedby={monthError ? 'month-error' : undefined}
              className="rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none aria-invalid:border-red-500" />
            {monthError && <p id="month-error" className="mt-1 text-xs text-red-600">{monthError}</p>}
          </div>
          <button type="submit" disabled={generating}
            className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60">
            {generating ? 'Generating…' : 'Generate dues'}
          </button>
        </div>
      </form>

      {serverError && (
        <div role="alert" className="mt-4 rounded-md bg-red-50 px-4 py-3 text-sm text-red-700">{serverError}</div>
      )}
      {outcome && (
        <div role="status" className={`mt-4 rounded-md px-4 py-3 text-sm ${
          outcome.tone === 'success' ? 'bg-green-50 text-green-800' : 'bg-slate-100 text-slate-700'}`}>
          {outcome.text}
        </div>
      )}
    </div>
  )
}
