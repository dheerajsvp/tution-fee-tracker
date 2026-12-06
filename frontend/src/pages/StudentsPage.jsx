import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { deactivateStudent, listStudents } from '../api/students'
import ConfirmModal from '../components/ConfirmModal'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import Pagination from '../components/Pagination'
import { useApi } from '../hooks/useApi'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import StudentFormModal from './StudentFormModal'

const PAGE_SIZE = 10

export default function StudentsPage() {
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState(undefined)   // undefined = form closed, null = new student, object = that student
  const [deactivating, setDeactivating] = useState(null)
  const [notice, setNotice] = useState('')

  // Wait until the user stops typing before asking the server
  const debouncedSearch = useDebouncedValue(search.trim(), 300)
  const request = useCallback(() => listStudents(debouncedSearch, page, PAGE_SIZE), [debouncedSearch, page])
  const { data, loading, error, reload } = useApi(request)

  function handleSearchChange(value) {
    setSearch(value)
    setPage(0)   // a new search starts from the first page
  }

  function handleSaved(message) {
    setEditing(undefined)
    setNotice(message)
    reload()
  }

  function openForm(student) {
    setNotice('')
    setEditing(student)
  }

  return (
    <div>
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-semibold text-slate-900">Students</h1>
        <button onClick={() => openForm(null)}
          className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
          New student
        </button>
      </div>

      <div className="mt-4">
        <label htmlFor="student-search" className="sr-only">Search students by name</label>
        <input id="student-search" type="search" value={search} onChange={(e) => handleSearchChange(e.target.value)}
          placeholder="Search by student name…"
          className="w-full max-w-sm rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none" />
      </div>

      {notice && (
        <div role="status" className="mt-4 rounded-md bg-green-50 px-4 py-2 text-sm text-green-700">{notice}</div>
      )}

      <div className="mt-6">
        {loading && <LoadingState label="Loading students…" />}
        {!loading && error && <ErrorBanner message={error} onRetry={reload} />}
        {!loading && !error && data.totalElements === 0 && (
          debouncedSearch ? (
            <EmptyState title="No students found" message={`No student name contains “${debouncedSearch}”.`} />
          ) : (
            <EmptyState title="No students yet" message="Add your first student and choose the batches they attend.">
              <button onClick={() => openForm(null)}
                className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700">
                New student
              </button>
            </EmptyState>
          )
        )}
        {!loading && !error && data.totalElements > 0 && (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className="w-full text-left text-sm">
                <caption className="sr-only">Students</caption>
                <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Student</th>
                    <th scope="col" className="px-4 py-3 font-medium">Parent</th>
                    <th scope="col" className="px-4 py-3 font-medium">Batches</th>
                    <th scope="col" className="px-4 py-3 font-medium">Status</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {data.content.map((student) => (
                    <tr key={student.id} className={student.active ? '' : 'bg-slate-50 text-slate-400'}>
                      <td className="px-4 py-3 font-medium">{student.name}</td>
                      <td className="px-4 py-3">
                        <div>{student.parentName}</div>
                        <div className="text-xs text-slate-500">
                          {student.parentPhone}{student.parentEmail && ` · ${student.parentEmail}`}
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap gap-1">
                          {student.batches.map((batch) => <BatchChip key={batch.id} batch={batch} />)}
                        </div>
                        {student.active && student.batches.every((batch) => !batch.active) && (
                          <p className="mt-1 text-xs text-amber-600">No active batches, so no dues will be generated</p>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                          student.active ? 'bg-green-100 text-green-700' : 'bg-slate-200 text-slate-600'}`}>
                          {student.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        <Link to={`/students/${student.id}/history`}
                          className="rounded px-2 py-1 text-indigo-600 hover:bg-indigo-50">History</Link>
                        <button onClick={() => openForm(student)}
                          className="rounded px-2 py-1 text-indigo-600 hover:bg-indigo-50">Edit</button>
                        {student.active && (
                          <button onClick={() => { setNotice(''); setDeactivating(student) }}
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
        <StudentFormModal student={editing} onClose={() => setEditing(undefined)} onSaved={handleSaved} />
      )}
      {deactivating && (
        <ConfirmModal
          title="Deactivate student?"
          confirmLabel="Deactivate"
          busyLabel="Deactivating…"
          onClose={() => setDeactivating(null)}
          onConfirm={async () => {
            await deactivateStudent(deactivating.id)
            setDeactivating(null)
            setNotice('Student deactivated')
            reload()
          }}
        >
          <strong>{deactivating.name}</strong> will get no new dues. Their existing dues, payments and fee history
          are kept. You can re-activate them later by editing them.
        </ConfirmModal>
      )}
    </div>
  )
}

/** An open batch is an indigo chip. A closed batch is grey and struck through, so it is obvious it will not be billed. */
function BatchChip({ batch }) {
  if (batch.active) {
    return <span className="rounded bg-indigo-50 px-2 py-0.5 text-xs text-indigo-700">{batch.name}</span>
  }
  return (
    <span title="This batch is inactive: no new dues are generated for it"
      className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-400">
      <span className="line-through">{batch.name}</span>
      <span className="ml-1 text-[10px] tracking-wide uppercase">inactive</span>
    </span>
  )
}
