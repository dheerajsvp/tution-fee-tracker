import { useCallback, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { listBatches } from '../api/batches'
import { getPendingDues } from '../api/reports'
import { listStudents } from '../api/students'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import Pagination from '../components/Pagination'
import StatusBadge from '../components/StatusBadge'
import { useApi } from '../hooks/useApi'
import { formatDate, formatMoney, formatMonth } from '../utils/format'

const PAGE_SIZE = 10
const NO_FILTERS = { month: '', batchId: '', studentId: '' }

const selectClass =
  'w-full rounded-md border border-stone-300 bg-white px-3 py-2 text-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-200 focus:outline-none'

export default function PendingDuesPage() {
  // The dashboard links here with ?month=2026-11 to open the list already filtered to that month
  const [searchParams] = useSearchParams()
  const [filters, setFilters] = useState({
    ...NO_FILTERS,
    month: searchParams.get('month') ?? '',
    batchId: searchParams.get('batchId') ?? '',
  })
  const [page, setPage] = useState(0)

  const request = useCallback(
    () => getPendingDues({ ...filters, page, size: PAGE_SIZE }),
    [filters, page],
  )
  const { data, loading, error, reload } = useApi(request)

  // Choices for the two dropdowns (the backend allows up to 100 per page, plenty for one centre)
  const loadBatches = useCallback(() => listBatches(0, 100), [])
  const loadStudents = useCallback(() => listStudents('', 0, 100), [])
  const batches = useApi(loadBatches)
  const students = useApi(loadStudents)

  function changeFilter(name, value) {
    setFilters((previous) => ({ ...previous, [name]: value }))
    setPage(0)   // a different filter starts from the first page
  }

  const filtersActive = Object.values(filters).some(Boolean)

  return (
    <div>
      <h1 className="text-2xl font-semibold tracking-tight text-stone-900">Pending dues</h1>
      <p className="mt-1 text-sm text-stone-600">
        Dues that still have something to pay. Rows past their due date (the 10th of the month) are highlighted.
      </p>

      <div className="mt-5 grid gap-3 rounded-lg border border-stone-200 bg-white p-4 sm:grid-cols-4">
        <div>
          <label htmlFor="filter-month" className="block text-xs font-medium text-stone-600">Month</label>
          <input id="filter-month" type="month" value={filters.month}
            onChange={(e) => changeFilter('month', e.target.value)} className={`mt-1 ${selectClass}`} />
        </div>
        <div>
          <label htmlFor="filter-batch" className="block text-xs font-medium text-stone-600">Batch</label>
          <select id="filter-batch" value={filters.batchId} onChange={(e) => changeFilter('batchId', e.target.value)}
            disabled={batches.loading || Boolean(batches.error)} className={`mt-1 ${selectClass}`}>
            <option value="">All batches</option>
            {batches.data?.content.map((batch) => (
              <option key={batch.id} value={batch.id}>{batch.name}{batch.active ? '' : ' (inactive)'}</option>
            ))}
          </select>
          {batches.error && <p className="mt-1 text-xs text-red-600">Could not load batches</p>}
        </div>
        <div>
          <label htmlFor="filter-student" className="block text-xs font-medium text-stone-600">Student</label>
          <select id="filter-student" value={filters.studentId} onChange={(e) => changeFilter('studentId', e.target.value)}
            disabled={students.loading || Boolean(students.error)} className={`mt-1 ${selectClass}`}>
            <option value="">All students</option>
            {students.data?.content.map((student) => (
              <option key={student.id} value={student.id}>{student.name}{student.active ? '' : ' (inactive)'}</option>
            ))}
          </select>
          {students.error && <p className="mt-1 text-xs text-red-600">Could not load students</p>}
        </div>
        <div className="flex items-end">
          <button onClick={() => { setFilters(NO_FILTERS); setPage(0) }} disabled={!filtersActive}
            className="w-full rounded-md border border-stone-300 px-3 py-2 text-sm hover:bg-stone-100 disabled:cursor-not-allowed disabled:opacity-40">
            Clear filters
          </button>
        </div>
      </div>

      <div className="mt-6">
        {loading && <LoadingState label="Loading pending dues…" />}
        {!loading && error && <ErrorBanner message={error} onRetry={reload} />}
        {!loading && !error && data.totalElements === 0 && (
          filtersActive ? (
            <EmptyState title="No pending dues match these filters" message="Try a different month, batch or student, or clear the filters." />
          ) : (
            <EmptyState title="Nothing is pending" message="Every due is paid, or no dues have been generated yet." />
          )
        )}
        {!loading && !error && data.totalElements > 0 && (
          <>
            <div className="overflow-x-auto rounded-lg border border-stone-200 bg-white">
              <table className="w-full text-left text-sm">
                <caption className="sr-only">Pending dues</caption>
                <thead className="border-b border-stone-200 bg-stone-50 text-xs uppercase tracking-wide text-stone-500">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Student</th>
                    <th scope="col" className="px-4 py-3 font-medium">Batch</th>
                    <th scope="col" className="px-4 py-3 font-medium">Month</th>
                    <th scope="col" className="px-4 py-3 font-medium">Due date</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Due</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Paid</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Outstanding</th>
                    <th scope="col" className="px-4 py-3 font-medium">Status</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-stone-100">
                  {data.content.map((row) => (
                    <tr key={row.dueId} className={row.overdue ? 'bg-red-50/60' : ''}>
                      <td className="px-4 py-3 font-medium">{row.studentName}</td>
                      <td className="px-4 py-3">{row.batchName}</td>
                      <td className="px-4 py-3">{formatMonth(row.month)}</td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        {formatDate(row.dueDate)}
                        {row.overdue && (
                          <span className="ml-2 rounded-full bg-red-50 px-2 py-0.5 text-xs font-medium text-red-700 ring-1 ring-inset ring-red-200">Overdue</span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right tabular-nums">{formatMoney(row.dueAmount)}</td>
                      <td className="px-4 py-3 text-right tabular-nums">{formatMoney(row.paid)}</td>
                      <td className={`px-4 py-3 text-right font-semibold tabular-nums ${row.overdue ? 'text-red-700' : ''}`}>
                        {formatMoney(row.outstanding)}
                      </td>
                      <td className="px-4 py-3"><StatusBadge status={row.status} /></td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        <Link to={`/payments/new?dueId=${row.dueId}`}
                          className="rounded px-2 py-1 text-brand-600 hover:bg-brand-50">Record payment</Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />
          </>
        )}
      </div>
    </div>
  )
}
