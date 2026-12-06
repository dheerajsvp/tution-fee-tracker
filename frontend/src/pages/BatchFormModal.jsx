import { useState } from 'react'
import { createBatch, updateBatch } from '../api/batches'
import { getErrorMessage } from '../api/errors'
import Modal from '../components/Modal'

const MAX_FEE = 99999999.99   // the database column is NUMERIC(10,2)

/** Checks the form before it is sent. The server validates again: this is only for quick feedback. */
function validate(values) {
  const errors = {}
  if (!values.name.trim()) errors.name = 'Name is required'
  else if (values.name.trim().length > 100) errors.name = 'Name must be 100 characters or fewer'

  if (!values.subject.trim()) errors.subject = 'Subject is required'
  else if (values.subject.trim().length > 100) errors.subject = 'Subject must be 100 characters or fewer'

  const fee = values.monthlyFee.trim()
  if (!fee) errors.monthlyFee = 'Monthly fee is required'
  else if (!/^\d+(\.\d{1,2})?$/.test(fee)) errors.monthlyFee = 'Enter a number of 0 or more, with at most 2 decimals'
  else if (Number(fee) > MAX_FEE) errors.monthlyFee = 'Monthly fee is too large'
  return errors
}

/** Create form when `batch` is null, edit form when a batch is given. */
export default function BatchFormModal({ batch, onClose, onSaved }) {
  const isEdit = batch !== null
  const [values, setValues] = useState({
    name: batch?.name ?? '',
    subject: batch?.subject ?? '',
    monthlyFee: batch ? String(batch.monthlyFee) : '',
    active: batch?.active ?? true,
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [saving, setSaving] = useState(false)

  function setField(field, value) {
    setValues((previous) => ({ ...previous, [field]: value }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const errors = validate(values)
    setFieldErrors(errors)
    setServerError('')
    if (Object.keys(errors).length > 0) return

    const payload = {
      name: values.name.trim(),
      subject: values.subject.trim(),
      monthlyFee: Number(values.monthlyFee),
      ...(isEdit && { active: values.active }),   // new batches always start active
    }
    setSaving(true)
    try {
      await (isEdit ? updateBatch(batch.id, payload) : createBatch(payload))
      onSaved(isEdit ? 'Batch updated' : 'Batch created')
    } catch (error) {
      setServerError(getErrorMessage(error))
      setSaving(false)
    }
  }

  const inputClass =
    'mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:ring-2 focus:ring-indigo-200 focus:outline-none aria-invalid:border-red-500'

  return (
    <Modal title={isEdit ? 'Edit batch' : 'New batch'} onClose={onClose} busy={saving}>
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {serverError && (
          <div role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{serverError}</div>
        )}

        <div>
          <label htmlFor="batch-name" className="block text-sm font-medium text-slate-700">Name</label>
          <input id="batch-name" autoFocus value={values.name} onChange={(e) => setField('name', e.target.value)}
            aria-invalid={Boolean(fieldErrors.name)} className={inputClass} placeholder="Maths Class 10" />
          {fieldErrors.name && <p className="mt-1 text-xs text-red-600">{fieldErrors.name}</p>}
        </div>

        <div>
          <label htmlFor="batch-subject" className="block text-sm font-medium text-slate-700">Subject</label>
          <input id="batch-subject" value={values.subject} onChange={(e) => setField('subject', e.target.value)}
            aria-invalid={Boolean(fieldErrors.subject)} className={inputClass} placeholder="Mathematics" />
          {fieldErrors.subject && <p className="mt-1 text-xs text-red-600">{fieldErrors.subject}</p>}
        </div>

        <div>
          <label htmlFor="batch-fee" className="block text-sm font-medium text-slate-700">Monthly fee (₹)</label>
          <input id="batch-fee" inputMode="decimal" value={values.monthlyFee} onChange={(e) => setField('monthlyFee', e.target.value)}
            aria-invalid={Boolean(fieldErrors.monthlyFee)} className={inputClass} placeholder="1500" />
          {fieldErrors.monthlyFee && <p className="mt-1 text-xs text-red-600">{fieldErrors.monthlyFee}</p>}
          <p className="mt-1 text-xs text-slate-500">A fee of 0 is allowed (a free batch), but no dues are generated for it.</p>
        </div>

        {isEdit && (
          <label className="flex items-center gap-2 text-sm text-slate-700">
            <input type="checkbox" checked={values.active} onChange={(e) => setField('active', e.target.checked)} />
            Active (inactive batches get no new students or dues)
          </label>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} disabled={saving}
            className="rounded-md border border-slate-300 px-4 py-2 text-sm hover:bg-slate-100 disabled:opacity-50">
            Cancel
          </button>
          <button type="submit" disabled={saving}
            className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60">
            {saving ? 'Saving…' : 'Save'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
