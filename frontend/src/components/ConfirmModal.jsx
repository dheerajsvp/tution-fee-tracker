import { useState } from 'react'
import { getErrorMessage } from '../api/errors'
import Modal from './Modal'

/**
 * "Are you sure?" dialog. `onConfirm` does the work and returns a promise; if it fails, the error is shown
 * here and the dialog stays open. If it succeeds, the caller closes the dialog.
 */
export default function ConfirmModal({ title, confirmLabel, busyLabel, onConfirm, onClose, children }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleConfirm() {
    setBusy(true)
    setError('')
    try {
      await onConfirm()
    } catch (err) {
      setError(getErrorMessage(err))
      setBusy(false)
    }
  }

  return (
    <Modal title={title} onClose={onClose} busy={busy}>
      <div className="text-sm text-stone-600">{children}</div>
      {error && <div role="alert" className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</div>}
      <div className="mt-5 flex justify-end gap-2">
        <button onClick={onClose} disabled={busy}
          className="btn-secondary disabled:opacity-50">Cancel</button>
        <button onClick={handleConfirm} disabled={busy}
          className="btn-danger disabled:opacity-60">
          {busy ? busyLabel : confirmLabel}
        </button>
      </div>
    </Modal>
  )
}
