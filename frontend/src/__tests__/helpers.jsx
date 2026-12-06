import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { AppRoutes } from '../App'

const base64url = (object) => btoa(JSON.stringify(object)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')

/** Puts a logged-in admin session (a token that expires in an hour) into localStorage, like a real login would. */
export function loginAsAdmin() {
  const payload = { sub: 'admin', exp: Math.floor(Date.now() / 1000) + 3600 }
  const token = `${base64url({ alg: 'HS384' })}.${base64url(payload)}.signature`
  localStorage.setItem('feetracker.session', JSON.stringify({ token, username: 'admin', role: 'ADMIN' }))
}

/** Renders the whole app (all routes, the login guard) with the browser address set to `url`. */
export function renderAppAt(url) {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <AppRoutes />
    </MemoryRouter>,
  )
}
