// The only file that touches localStorage. The session is { token, username, role }.
// Keeping it in localStorage is what lets a page refresh keep you logged in.

const SESSION_KEY = 'feetracker.session'

export function saveSession(session) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY)
}

/** Returns the saved session, or null if there is none, it is corrupt, or its token has expired. */
export function loadSession() {
  try {
    const session = JSON.parse(localStorage.getItem(SESSION_KEY))
    if (session?.token && !isTokenExpired(session.token)) {
      return session
    }
  } catch {
    // corrupt JSON: treat as logged out
  }
  clearSession()
  return null
}

export function getToken() {
  return loadSession()?.token ?? null
}

/** A JWT is header.payload.signature; the payload (base64url JSON) holds "exp" in seconds. */
function isTokenExpired(token) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return payload.exp * 1000 <= Date.now()
  } catch {
    return true
  }
}
