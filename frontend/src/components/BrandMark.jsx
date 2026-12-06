/** The small rupee badge used as the app's logo (login page and header). Decorative, so hidden from screen readers. */
export default function BrandMark({ className = 'h-9 w-9 text-lg' }) {
  return (
    <span aria-hidden="true"
      className={`grid place-items-center rounded-lg bg-brand-600 font-semibold text-white ${className}`}>
      ₹
    </span>
  )
}
