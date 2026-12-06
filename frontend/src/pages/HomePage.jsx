import { useAuth } from '../auth/useAuth'

// Placeholder landing page for this step. The real Dashboard replaces it in a later commit.
export default function HomePage() {
  const { user, logout } = useAuth()

  return (
    <main className="mx-auto max-w-3xl px-4 py-10">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-semibold text-slate-900">Fee Tracker</h1>
        <button
          onClick={logout}
          className="rounded-md border border-slate-300 px-3 py-1.5 text-sm text-slate-700 hover:bg-slate-100"
        >
          Log out
        </button>
      </div>
      <p className="mt-6 text-slate-700">
        Logged in as <strong>{user.username}</strong> ({user.role}).
      </p>
    </main>
  )
}
