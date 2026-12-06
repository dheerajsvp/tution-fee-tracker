import axios from 'axios'
import { clearSession, getToken } from '../auth/session'

// Every request goes to /api/... (forwarded to Spring Boot by the Vite dev proxy).
const client = axios.create({ baseURL: '/api' })

// Attach the JWT to every request.
client.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// If the server says 401 (token missing, expired or invalid), the session is over: clear it and go to the login page.
// The login request itself is excluded, because a wrong password also answers 401 and must show an error instead.
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginRequest = error.config?.url?.includes('/auth/login')
    if (error.response?.status === 401 && !isLoginRequest) {
      clearSession()
      window.location.assign('/login')
    }
    return Promise.reject(error)
  },
)

export default client
