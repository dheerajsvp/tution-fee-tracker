import { useEffect } from 'react'

/** A dialog on top of the page. Escape or a click on the dark background closes it (unless `busy`). */
export default function Modal({ title, onClose, busy = false, wide = false, children }) {
  useEffect(() => {
    function onKeyDown(event) {
      if (event.key === 'Escape' && !busy) onClose()
    }
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [onClose, busy])

  return (
    <div
      className="fixed inset-0 z-10 flex items-center justify-center bg-stone-900/40 px-4"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !busy) onClose()
      }}
    >
      <div role="dialog" aria-modal="true" aria-labelledby="modal-title" className={`max-h-[90vh] w-full overflow-y-auto rounded-lg border border-stone-200 bg-white p-7 ${wide ? 'max-w-lg' : 'max-w-md'}`}>
        <h2 id="modal-title" className="text-lg font-semibold text-stone-900">{title}</h2>
        <div className="mt-4">{children}</div>
      </div>
    </div>
  )
}
