import client from './client'

// One small function per backend endpoint, so pages never build URLs themselves.

export async function listBatches(page, size) {
  const { data } = await client.get('/batches', { params: { page, size } })
  return data   // { content, page, size, totalElements, totalPages }
}

export async function createBatch(batch) {
  const { data } = await client.post('/batches', batch)
  return data
}

export async function updateBatch(id, batch) {
  const { data } = await client.put(`/batches/${id}`, batch)
  return data
}

/** "Delete" on the backend only deactivates the batch. */
export async function deactivateBatch(id) {
  await client.delete(`/batches/${id}`)
}
