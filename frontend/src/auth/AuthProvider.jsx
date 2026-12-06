import { useState } from 'react'
import client from '../api/client'
import { AuthContext } from './authContext'
import { clearSession, loadSession, saveSession } from './session'

export default function AuthProvider({ children }) {
  // Starting from localStorage (not from null) is what keeps you logged in after a page refresh.
  const [user, setUser] = useState(() => loadSession())

  async function login(username, password) {
    const { data } = await client.post('/auth/login', { username, password })
    const session = { token: data.token, username: data.username, role: data.role }
    saveSession(session)
    setUser(session)
  }

  function logout() {
    clearSession()
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, isAuthenticated: user !== null, login, logout }}>
      {children}
    </AuthContext.Provider>
  )
}
