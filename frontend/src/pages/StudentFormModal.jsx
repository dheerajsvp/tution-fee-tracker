import { useCallback, useState } from 'react'
import { listBatches } from '../api/batches'
import { getErrorMessage } from '../api/errors'
import { createStudent, updateStudent } from '../api/students'
import ErrorBanner from '../components/ErrorBanner'
import LoadingState from '../components/LoadingState'
import Modal from '../components/Modal'
import TextField from '../components/TextField'
import { useApi } from '../hooks/useApi'
import { formatMoney } from '../utils/format'

const PHONE_PATTERN = /^[0-9+\-\s]{7,20}$/          // same rule as the backend
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/   // quick sanity check, the server checks properly

/** Checks the form before it is sent. The server validates again: this is only for quick feedback. */
function validate(values) {
  const errors = {}
  if (!values.name.trim()) errors.name = 'Student name is required'
  else if (values.name.trim().length > 100) errors.name = 'Name must be 100 characters or fewer'

  if (!values.parentName.trim()) errors.parentName = 'Parent name is required'
  else if (values.parentName.trim().length > 100) errors.parentName = 'Name must be 100 characters or fewer'

  if (!values.parentPhone.trim()) errors.parentPhone = 'Parent phone is required'
  else if (!PHONE_PATTERN.test(values.parentPhone.trim())) errors.parentPhone = 'Enter a valid phone number (7-20 digits, + - or spaces)'

  const email = values.parentEmail.trim()
  if (email && (!EMAIL_PATTERN.test(email) || email.length > 150)) errors.parentEmail = 'Enter a valid email address'

  if (values.batchIds.size === 0) errors.batchIds = 'Choose at least one batch'
  return errors
}

/** Create form when `student` is null, edit form when a student is given. */
export default function StudentFormModal({ student, onClose, onSaved }) {
  const isEdit = student !== null
  const originalBatchIds = new Set(student?.batches.map((batch) => batch.id) ?? [])

  const [values, setValues] = useState({
    name: student?.name ?? '',
    parentName: student?.parentName ?? '',
    parentPhone: student?.parentPhone ?? '',
    parentEmail: student?.parentEmail ?? '',
    batchIds: new Set(originalBatchIds),
    active: student?.active ?? true,
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [saving, setSaving] = useState(false)

  // The batches to choose from (the backend allows up to 100 per page, plenty for one centre)
  const loadBatches = useCallback(() => listBatches(0, 100), [])
  const batches = useApi(loadBatches)

  function setField(field, value) {
    setValues((previous) => ({ ...previous, [field]: value }))
  }

  function toggleBatch(batchId) {
    setValues((previous) => {
      const batchIds = new Set(previous.batchIds)
      if (batchIds.has(batchId)) batchIds.delete(batchId)
      else batchIds.add(batchId)
      return { ...previous, batchIds }
    })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const errors = validate(values)
    setFieldErrors(errors)
    setServerError('')
    if (Object.keys(errors).length > 0) return

    const payload = {
      name: values.name.trim(),
      parentName: values.parentName.trim(),
      parentPhone: values.parentPhone.trim(),
      parentEmail: values.parentEmail.trim() || null,
      batchIds: [...values.batchIds],
      ...(isEdit && { active: values.active }),   // new students always start active
    }
    setSaving(true)
    try {
      await (isEdit ? updateStudent(student.id, payload) : createStudent(payload))
      onSaved(isEdit ? 'Student updated' : 'Student created')
    } catch (error) {
      setServerError(getErrorMessage(error))
      setSaving(false)
    }
  }

  return (
    <Modal title={isEdit ? 'Edit student' : 'New student'} onClose={onClose} busy={saving} wide>
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {serverError && (
          <div role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{serverError}</div>
        )}

        <TextField id="student-name" label="Student name" autoFocus value={values.name}
          onChange={(e) => setField('name', e.target.value)} error={fieldErrors.name} />
        <TextField id="parent-name" label="Parent name" value={values.parentName}
          onChange={(e) => setField('parentName', e.target.value)} error={fieldErrors.parentName} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField id="parent-phone" label="Parent phone" inputMode="tel" value={values.parentPhone}
            onChange={(e) => setField('parentPhone', e.target.value)} error={fieldErrors.parentPhone} />
          <TextField id="parent-email" label="Parent email (optional)" type="email" value={values.parentEmail}
            onChange={(e) => setField('parentEmail', e.target.value)} error={fieldErrors.parentEmail} />
        </div>

        <fieldset>
          <legend className="text-sm font-medium text-slate-700">Batches</legend>
          {batches.loading && <LoadingState label="Loading batches…" />}
          {!batches.loading && batches.error && <ErrorBanner message={batches.error} onRetry={batches.reload} />}
          {!batches.loading && !batches.error && batches.data.content.length === 0 && (
            <p className="mt-2 text-sm text-slate-500">There are no batches yet. Create a batch first, then add students.</p>
          )}
          {!batches.loading && !batches.error && batches.data.content.length > 0 && (
            <ul className="mt-2 max-h-48 space-y-1 overflow-y-auto rounded-md border border-slate-200 p-2">
              {batches.data.content.map((batch) => {
                // Joining an inactive batch is rejected by the backend. A student who is already in one can stay or leave.
                const locked = !batch.active && !originalBatchIds.has(batch.id)
                return (
                  <li key={batch.id}>
                    <label className={`flex items-center gap-2 rounded px-2 py-1 text-sm ${locked ? 'text-slate-400' : 'hover:bg-slate-50'}`}>
                      <input type="checkbox" disabled={locked} checked={values.batchIds.has(batch.id)}
                        onChange={() => toggleBatch(batch.id)} />
                      <span className="font-medium">{batch.name}</span>
                      <span className="text-slate-500">{batch.subject} · {formatMoney(batch.monthlyFee)}</span>
                      {!batch.active && <span className="ml-auto text-xs">inactive</span>}
                    </label>
                  </li>
                )
              })}
            </ul>
          )}
          {fieldErrors.batchIds && <p className="mt-1 text-xs text-red-600">{fieldErrors.batchIds}</p>}
        </fieldset>

        {isEdit && (
          <label className="flex items-center gap-2 text-sm text-slate-700">
            <input type="checkbox" checked={values.active} onChange={(e) => setField('active', e.target.checked)} />
            Active (inactive students get no new dues)
          </label>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} disabled={saving}
            className="rounded-md border border-slate-300 px-4 py-2 text-sm hover:bg-slate-100 disabled:opacity-50">
            Cancel
          </button>
          <button type="submit" disabled={saving || batches.loading || Boolean(batches.error)}
            className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60">
            {saving ? 'Saving…' : 'Save'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
