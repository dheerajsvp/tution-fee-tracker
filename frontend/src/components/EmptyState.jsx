import { InboxIcon } from './icons'

/** Shown when a list has no rows. `children` can hold a call to action, like a button. */
export default function EmptyState({ title, message, children }) {
  return (
    <div className="rounded-xl border border-dashed border-slate-300 bg-white px-6 py-14 text-center">
      <span className="mx-auto grid h-12 w-12 place-items-center rounded-full bg-brand-50 text-brand-600">
        <InboxIcon className="h-6 w-6" />
      </span>
      <p className="mt-3 font-medium text-slate-800">{title}</p>
      {message && <p className="mt-1 text-sm text-slate-500">{message}</p>}
      {children && <div className="mt-4">{children}</div>}
    </div>
  )
}
