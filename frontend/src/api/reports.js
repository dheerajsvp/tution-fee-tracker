import client from './client'

/**
 * One page of dues that still have something outstanding.
 * month ("2026-11"), batchId and studentId are optional filters: an empty value is simply not sent.
 */
export async function getPendingDues({ month, batchId, studentId, page, size }) {
  const params = { page, size }
  if (month) params.month = month
  if (batchId) params.batchId = batchId
  if (studentId) params.studentId = studentId
  const { data } = await client.get('/reports/pending', { params })
  return data   // { content: [rows], page, size, totalElements, totalPages }
}

/** Totals for one month ("2026-11"): { month, totalDue, collected, pending }, where pending = totalDue - collected. */
export async function getDashboard(month) {
  const { data } = await client.get('/dashboard', { params: { month } })
  return data
}

/** The months that have at least one due, newest first, for example ["2026-11", "2026-10"]. */
export async function getMonthsWithDues() {
  const { data } = await client.get('/dues/months')
  return data
}

/** The month's totals split by batch, most pending first: [{ batchId, batchName, totalDue, collected, pending }]. */
export async function getDashboardByBatch(month) {
  const { data } = await client.get('/dashboard/batches', { params: { month } })
  return data
}
