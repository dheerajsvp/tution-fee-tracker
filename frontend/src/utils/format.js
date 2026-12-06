// The centre is in India, so amounts are shown in rupees (an assumption, noted in the README).
const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })

export function formatMoney(amount) {
  return money.format(amount)
}
