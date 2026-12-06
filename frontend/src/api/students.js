import client from './client'

export async function listStudents(search, page, size) {
  const { data } = await client.get('/students', { params: { search, page, size } })
  return data   // { content, page, size, totalElements, totalPages }
}

export async function createStudent(student) {
  const { data } = await client.post('/students', student)
  return data
}

export async function updateStudent(id, student) {
  const { data } = await client.put(`/students/${id}`, student)
  return data
}

/** "Delete" on the backend only deactivates the student, so their fee history is kept. */
export async function deactivateStudent(id) {
  await client.delete(`/students/${id}`)
}

/**
 * Everything one student has been billed and has paid, oldest month first:
 * { studentId, studentName, active, totalDue, totalPaid, totalOutstanding, dues: [{ ..., payments: [...] }] }
 */
export async function getFeeHistory(studentId) {
  const { data } = await client.get(`/students/${studentId}/fee-history`)
  return data
}
