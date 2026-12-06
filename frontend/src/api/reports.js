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
