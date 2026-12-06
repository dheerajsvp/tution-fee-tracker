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
