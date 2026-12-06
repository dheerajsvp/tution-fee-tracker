import { createContext } from 'react'

// The shared container for "who is logged in". The provider fills it (AuthProvider.jsx)
// and components read it through the useAuth hook (useAuth.js).
export const AuthContext = createContext(null)
