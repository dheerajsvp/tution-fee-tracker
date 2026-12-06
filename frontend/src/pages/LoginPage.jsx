import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { getErrorMessage } from '../api/errors'
import { useAuth } from '../auth/useAuth'
import BrandMark from '../components/BrandMark'
import { ClockIcon, GenerateIcon, ReceiptIcon } from '../components/icons'

const FEATURES = [
  { icon: GenerateIcon, text: "Generate a month's dues in one click" },
  { icon: ReceiptIcon, text: 'Take part payments and print receipts' },
  { icon: ClockIcon, text: 'See overdue fees at a glance' },
]

export default function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // Where to go after logging in: the page they tried to open, or the home page
  const destination = location.state?.from?.pathname ?? '/'

  if (isAuthenticated) {
    return <Navigate to={destination} replace />
  }

  function validate() {
    const errors = {}
    if (!username.trim()) errors.username = 'Username is required'
    if (!password) errors.password = 'Password is required'
    return errors
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const errors = validate()
    setFieldErrors(errors)
    setServerError('')
    if (Object.keys(errors).length > 0) {
      return   // do not call the server with an invalid form
    }

    setSubmitting(true)
    try {
      await login(username.trim(), password)
      navigate(destination, { replace: true })
    } catch (error) {
      setServerError(getErrorMessage(error))
      setSubmitting(false)
    }
  }

  const inputClass =
    'mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm shadow-sm focus:border-brand-500 focus:ring-2 focus:ring-brand-200 focus:outline-none aria-invalid:border-red-500'

  return (
    <main className="grid min-h-screen lg:grid-cols-2">
      {/* Left: what the app is for. Hidden on small screens, where the form gets all the room. */}
      <aside className="relative hidden overflow-hidden bg-gradient-to-br from-brand-600 via-brand-700 to-brand-900 p-12 text-white lg:flex lg:flex-col lg:justify-between">
        <div aria-hidden="true" className="absolute -top-24 -right-24 h-72 w-72 rounded-full bg-white/10" />
        <div aria-hidden="true" className="absolute -bottom-32 -left-16 h-80 w-80 rounded-full bg-white/5" />

        <div className="relative flex items-center gap-3">
          <span aria-hidden="true" className="grid h-10 w-10 place-items-center rounded-xl bg-white/15 text-xl font-bold ring-1 ring-white/30">₹</span>
          <span className="text-xl font-semibold tracking-tight">Fee Tracker</span>
        </div>

        <div className="relative">
          <p className="text-4xl leading-tight font-bold tracking-tight">Know who has paid,<br />and who hasn&apos;t.</p>
          <p className="mt-4 max-w-md text-brand-100">
            Monthly fees, part payments and pending dues for your tuition centre, in one place.
          </p>
          <ul className="mt-8 space-y-4">
            {FEATURES.map(({ icon: FeatureIcon, text }) => (
              <li key={text} className="flex items-center gap-3 text-sm text-brand-50">
                <span className="grid h-9 w-9 place-items-center rounded-lg bg-white/10 ring-1 ring-white/20">
                  <FeatureIcon className="h-5 w-5" />
                </span>
                {text}
              </li>
            ))}
          </ul>
        </div>

        <p className="relative text-xs text-brand-200">Tuition centre fee management</p>
      </aside>

      {/* Right: the sign-in form */}
      <div className="flex items-center justify-center bg-gradient-to-br from-brand-50 via-white to-slate-100 px-4 py-12">
        <div className="w-full max-w-sm">
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <BrandMark />
            <span className="text-lg font-semibold text-slate-900">Fee Tracker</span>
          </div>

          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Sign in</h1>
          <p className="mt-1 text-sm text-slate-500">Sign in to manage fees and dues.</p>

          <form onSubmit={handleSubmit} noValidate className="mt-7 space-y-4 rounded-2xl bg-white p-6 shadow-lg ring-1 ring-slate-200">
            {serverError && (
              <div role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">
                {serverError}
              </div>
            )}

            <div>
              <label htmlFor="username" className="block text-sm font-medium text-slate-700">Username</label>
              <input id="username" type="text" autoComplete="username" autoFocus value={username}
                onChange={(e) => setUsername(e.target.value)} aria-invalid={Boolean(fieldErrors.username)} className={inputClass} />
              {fieldErrors.username && <p className="mt-1 text-xs text-red-600">{fieldErrors.username}</p>}
            </div>

            <div>
              <label htmlFor="password" className="block text-sm font-medium text-slate-700">Password</label>
              <input id="password" type="password" autoComplete="current-password" value={password}
                onChange={(e) => setPassword(e.target.value)} aria-invalid={Boolean(fieldErrors.password)} className={inputClass} />
              {fieldErrors.password && <p className="mt-1 text-xs text-red-600">{fieldErrors.password}</p>}
            </div>

            <button type="submit" disabled={submitting} className="btn-primary w-full">
              {submitting ? 'Signing in…' : 'Sign in'}
            </button>
          </form>
        </div>
      </div>
    </main>
  )
}
