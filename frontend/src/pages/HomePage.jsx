import { useAuth } from '../auth/useAuth'

// Placeholder for now. The real Dashboard replaces it in a later commit.
export default function HomePage() {
  const { user } = useAuth()

  return (
    <div>
      <h1 className="text-2xl font-semibold text-slate-900">Welcome, {user.username}</h1>
      <p className="mt-2 text-slate-600">Use the menu above to manage batches. More pages are coming.</p>
    </div>
  )
}
