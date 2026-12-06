import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import AuthProvider from './auth/AuthProvider'
import ProtectedRoute from './auth/ProtectedRoute'
import AppLayout from './components/AppLayout'
import DashboardPage from './pages/DashboardPage'
import BatchesPage from './pages/BatchesPage'
import FeeHistoryPage from './pages/FeeHistoryPage'
import GenerateDuesPage from './pages/GenerateDuesPage'
import PendingDuesPage from './pages/PendingDuesPage'
import ReceiptPage from './pages/ReceiptPage'
import RecordPaymentPage from './pages/RecordPaymentPage'
import StudentsPage from './pages/StudentsPage'
import LoginPage from './pages/LoginPage'

/** All the pages and which ones need a login. Kept separate from the router so tests can wrap it in a MemoryRouter. */
export function AppRoutes() {
  return (
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />

        {/* Everything inside here needs a logged-in user */}
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/batches" element={<BatchesPage />} />
            <Route path="/students" element={<StudentsPage />} />
            <Route path="/students/:id/history" element={<FeeHistoryPage />} />
            <Route path="/dues/generate" element={<GenerateDuesPage />} />
            <Route path="/dues/pending" element={<PendingDuesPage />} />
            <Route path="/payments/new" element={<RecordPaymentPage />} />
            <Route path="/receipts/:id" element={<ReceiptPage />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <AppRoutes />
    </BrowserRouter>
  )
}
