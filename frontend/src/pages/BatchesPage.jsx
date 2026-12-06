import { useCallback, useState } from 'react'
import { deactivateBatch, listBatches } from '../api/batches'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import ConfirmModal from '../components/ConfirmModal'
import LoadingState from '../components/LoadingState'
import Pagination from '../components/Pagination'
import { useApi } from '../hooks/useApi'
import { formatMoney } from '../utils/format'
import BatchFormModal from './BatchFormModal'

const PAGE_SIZE = 10

export default function BatchesPage() {
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState(undefined)   // undefined = form closed, null = new batch, object = that batch
  const [deactivating, setDeactivating] = useState(null)
  const [notice, setNotice] = useState('')

  const request = useCallback(() => listBatches(page, PAGE_SIZE), [page])
  const { data, loading, error, reload } = useApi(request)

  function handleSaved(message) {
    setEditing(undefined)
    setNotice(message)
    reload()
  }

  function handleDeactivated() {
    setDeactivating(null)
    setNotice('Batch deactivated')
    reload()
  }

  return (
    <div>
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-semibold text-slate-900">Batches</h1>
        <button onClick={() => { setNotice(''); setEditing(null) }}
          className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
          New batch
        </button>
      </div>

      {notice && (
        <div role="status" className="mt-4 rounded-md bg-green-50 px-4 py-2 text-sm text-green-700">{notice}</div>
      )}

      <div className="mt-6">
        {loading && <LoadingState label="Loading batches…" />}
        {!loading && error && <ErrorBanner message={error} onRetry={reload} />}
        {!loading && !error && data.totalElements === 0 && (
          <EmptyState title="No batches yet" message="Create your first batch to start enrolling students.">
            <button onClick={() => setEditing(null)}
              className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
              New batch
            </button>
          </EmptyState>
        )}
        {!loading && !error && data.totalElements > 0 && (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className="w-full text-left text-sm">
                <caption className="sr-only">Batches</caption>
                <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Name</th>
                    <th scope="col" className="px-4 py-3 font-medium">Subject</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Monthly fee</th>
                    <th scope="col" className="px-4 py-3 font-medium">Status</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {data.content.map((batch) => (
                    <tr key={batch.id} className={batch.active ? '' : 'bg-slate-50 text-slate-400'}>
                      <td className="px-4 py-3 font-medium">{batch.name}</td>
                      <td className="px-4 py-3">{batch.subject}</td>
                      <td className="px-4 py-3 text-right tabular-nums">{formatMoney(batch.monthlyFee)}</td>
                      <td className="px-4 py-3">
                        <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                          batch.active ? 'bg-green-100 text-green-700' : 'bg-slate-200 text-slate-600'}`}>
                          {batch.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right">
                        <button onClick={() => { setNotice(''); setEditing(batch) }}
                          className="rounded px-2 py-1 text-indigo-600 hover:bg-indigo-50">Edit</button>
                        {batch.active && (
                          <button onClick={() => { setNotice(''); setDeactivating(batch) }}
                            className="rounded px-2 py-1 text-red-600 hover:bg-red-50">Deactivate</button>
                        )}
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

      {editing !== undefined && (
        <BatchFormModal batch={editing} onClose={() => setEditing(undefined)} onSaved={handleSaved} />
      )}
      {deactivating && (
        <ConfirmModal
          title="Deactivate batch?"
          confirmLabel="Deactivate"
          busyLabel="Deactivating…"
          onClose={() => setDeactivating(null)}
          onConfirm={async () => {
            await deactivateBatch(deactivating.id)
            handleDeactivated()
          }}
        >
          <strong>{deactivating.name}</strong> will get no new students and no new dues. Existing dues, payments and
          enrolments are kept. You can re-activate it later by editing it.
        </ConfirmModal>
      )}
    </div>
  )
}
