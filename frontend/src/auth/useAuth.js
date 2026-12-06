import { useContext } from 'react'
import { AuthContext } from './authContext'

/** Gives a component the logged-in user plus login() and logout(). */
export function useAuth() {
  const context = useContext(AuthContext)
  if (context === null) {
    throw new Error('useAuth must be used inside <AuthProvider>')
  }
  return context
}
