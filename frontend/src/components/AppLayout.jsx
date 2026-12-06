import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

// Add a line here when a new page is built.
const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/batches', label: 'Batches' },
  { to: '/students', label: 'Students' },
  { to: '/dues/generate', label: 'Generate Dues' },
  { to: '/dues/pending', label: 'Pending Dues' },
]

/** The frame around every private page: top bar with navigation and Log out, then the page itself. */
export default function AppLayout() {
  const { user, logout } = useAuth()

  const linkClass = ({ isActive }) =>
    `rounded-md px-3 py-1.5 text-sm font-medium ${
      isActive ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:bg-slate-100'
    }`

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white print:hidden">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-4 py-3">
          <div className="flex items-center gap-6">
            <span className="text-lg font-semibold text-slate-900">Fee Tracker</span>
            <nav aria-label="Main" className="flex flex-wrap gap-1">
              {NAV_ITEMS.map((item) => (
                <NavLink key={item.to} to={item.to} end={item.end} className={linkClass}>
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </div>
          <div className="flex items-center gap-3 text-sm text-slate-600">
            <span>{user.username}</span>
            <button onClick={logout} className="rounded-md border border-slate-300 px-3 py-1.5 hover:bg-slate-100">
              Log out
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}
