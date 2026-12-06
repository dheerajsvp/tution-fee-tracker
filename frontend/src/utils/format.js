// The centre is in India, so amounts are shown in rupees (an assumption, noted in the README).
const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })

export function formatMoney(amount) {
  return money.format(amount)
}

/** "2026-12" becomes "December 2026". */
export function formatMonth(yearMonth) {
  const [year, month] = yearMonth.split('-').map(Number)
  return new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric' }).format(new Date(year, month - 1, 1))
}

/** This month as "2026-12": the format of <input type="month"> and of the API's month parameter. */
export function currentMonth() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

/** "2026-11-10" becomes "10 Nov 2026". */
export function formatDate(isoDate) {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(year, month - 1, day))
}

/** Today as "2026-12-06" (local date): the format of <input type="date"> and of the API. */
export function today() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

export const PAYMENT_MODES = [
  { value: 'CASH', label: 'Cash' },
  { value: 'UPI', label: 'UPI' },
  { value: 'CARD', label: 'Card' },
  { value: 'BANK', label: 'Bank transfer' },
]

export function formatMode(mode) {
  return PAYMENT_MODES.find((option) => option.value === mode)?.label ?? mode
}
