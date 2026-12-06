import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import BrandMark from './BrandMark'
import { BatchesIcon, ClockIcon, DashboardIcon, GenerateIcon, StudentsIcon } from './icons'

// Add a line here when a new page is built.
const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', end: true, icon: DashboardIcon },
  { to: '/batches', label: 'Batches', icon: BatchesIcon },
  { to: '/students', label: 'Students', icon: StudentsIcon },
  { to: '/dues/generate', label: 'Generate Dues', icon: GenerateIcon },
  { to: '/dues/pending', label: 'Pending Dues', icon: ClockIcon },
]

/** The frame around every private page: a top bar with the logo, navigation and the signed-in user, then the page itself. */
export default function AppLayout() {
  const { user, logout } = useAuth()

  const linkClass = ({ isActive }) =>
    `flex items-center gap-1.5 whitespace-nowrap rounded-md px-3 py-1.5 text-sm font-medium transition-colors ${
      isActive ? 'bg-brand-600 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
    }`

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/90 backdrop-blur print:hidden">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-x-6 gap-y-2 px-4 py-3">
          <div className="flex items-center gap-2.5">
            <BrandMark />
            <div className="leading-tight">
              <span className="block text-base font-semibold text-slate-900">Fee Tracker</span>
              <span className="block text-xs text-slate-500">Tuition centre</span>
            </div>
          </div>

          {/* On small screens the menu moves to its own row and scrolls sideways if it does not fit */}
          <nav aria-label="Main" className="order-last -mx-1 flex w-full gap-1 overflow-x-auto px-1 sm:order-none sm:mx-0 sm:w-auto sm:px-0">
            {NAV_ITEMS.map((item) => (
              <NavLink key={item.to} to={item.to} end={item.end} className={linkClass}>
                <item.icon className="h-4 w-4" />
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="flex items-center gap-3 text-sm">
            <span className="flex items-center gap-2 text-slate-700">
              <span aria-hidden="true" className="grid h-7 w-7 place-items-center rounded-full bg-brand-100 text-xs font-semibold text-brand-700 uppercase">
                {user.username.charAt(0)}
              </span>
              {user.username}
            </span>
            <button onClick={logout} className="btn-secondary px-3 py-1.5">Log out</button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}
