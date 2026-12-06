import { useEffect, useState } from 'react'
import { getErrorMessage } from '../api/errors'

/**
 * Runs `request` (a function returning a promise) and tracks its loading / error / data state.
 * It runs again when `request` changes, so wrap it in useCallback with the values it depends on (page, filters...).
 * reload() runs it again on demand.
 *
 * "Loading" is not stored: a saved result only counts if it belongs to the CURRENT request and reload count.
 * Anything else means we are still waiting. This also means an answer that arrives late, after a newer
 * request started, is simply never shown.
 */
export function useApi(request) {
  const [result, setResult] = useState({ request: null, reloadCount: -1, data: null, error: '' })
  const [reloadCount, setReloadCount] = useState(0)

  useEffect(() => {
    let ignore = false
    request()
      .then((data) => {
        if (!ignore) setResult({ request, reloadCount, data, error: '' })
      })
      .catch((error) => {
        if (!ignore) setResult({ request, reloadCount, data: null, error: getErrorMessage(error) })
      })
    return () => {
      ignore = true
    }
  }, [request, reloadCount])

  const loading = result.request !== request || result.reloadCount !== reloadCount
  return {
    data: loading ? null : result.data,
    error: loading ? '' : result.error,
    loading,
    reload: () => setReloadCount((count) => count + 1),
  }
}
