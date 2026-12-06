import client from './client'

/** month looks like "2026-12". Returns { created, skipped }. Safe to call again: existing dues are never duplicated. */
export async function generateDues(month) {
  const { data } = await client.post('/dues/generate', null, { params: { month } })
  return data
}
