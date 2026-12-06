import client from './client'

/** One due with its CURRENT balance (computed by the server): { dueId, studentName, batchName, month, dueAmount, paid, outstanding, status, overdue, ... } */
export async function getDue(dueId) {
  const { data } = await client.get(`/dues/${dueId}`)
  return data
}

/** payment = { dueId, amount, paidOn: "2026-12-06", mode: "CASH" | "UPI" | "CARD" | "BANK" }. Overpaying is rejected with 409. */
export async function recordPayment(payment) {
  const { data } = await client.post('/payments', payment)
  return data   // { id, receiptNumber, dueId, amount, paidOn, mode, balance: {...} }
}

export async function getReceipt(paymentId) {
  const { data } = await client.get(`/payments/${paymentId}/receipt`)
  return data
}
