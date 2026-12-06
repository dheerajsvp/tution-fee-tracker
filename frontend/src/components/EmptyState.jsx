/** Shown when a list has no rows. `children` can hold a call to action, like a button. */
export default function EmptyState({ title, message, children }) {
  return (
    <div className="rounded-lg border border-dashed border-slate-300 px-6 py-14 text-center">
      <p className="font-medium text-slate-800">{title}</p>
      {message && <p className="mt-1 text-sm text-slate-500">{message}</p>}
      {children && <div className="mt-4">{children}</div>}
    </div>
  )
}
