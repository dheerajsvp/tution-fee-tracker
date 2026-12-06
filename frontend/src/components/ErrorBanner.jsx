/** Shows an error message, with an optional Retry button. */
export default function ErrorBanner({ message, onRetry }) {
  return (
    <div role="alert" className="flex items-center justify-between gap-4 rounded-md bg-red-50 px-4 py-3 text-sm text-red-700">
      <span>{message}</span>
      {onRetry && (
        <button onClick={onRetry} className="shrink-0 rounded border border-red-300 px-3 py-1 font-medium hover:bg-red-100">
          Retry
        </button>
      )}
    </div>
  )
}
