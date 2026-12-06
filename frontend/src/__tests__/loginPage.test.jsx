import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import client from '../api/client'
import * as batchesApi from '../api/batches'
import * as reportsApi from '../api/reports'
import { loginAsAdmin, renderAppAt } from './helpers'

vi.mock('../api/client', () => ({ default: { post: vi.fn(), get: vi.fn() } }))
vi.mock('../api/reports', () => ({ getDashboard: vi.fn(), getMonthsWithDues: vi.fn(), getPendingDues: vi.fn() }))
vi.mock('../api/batches', () => ({ listBatches: vi.fn() }))

describe('login page', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    localStorage.clear()   // every test starts logged out
    reportsApi.getMonthsWithDues.mockResolvedValue([])
    reportsApi.getDashboard.mockResolvedValue({ month: '2026-12', totalDue: 0, collected: 0, pending: 0 })
    batchesApi.listBatches.mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
  })

  it('a logged-out visitor is sent to the login page', async () => {
    renderAppAt('/')

    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeTruthy()
  })

  it('asks for both fields before calling the server', async () => {
    const user = userEvent.setup()
    renderAppAt('/login')

    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByText('Username is required')).toBeTruthy()
    expect(screen.getByText('Password is required')).toBeTruthy()
    expect(client.post).not.toHaveBeenCalled()
  })

  it("shows the server's message when the password is wrong, and stays on the login page", async () => {
    const user = userEvent.setup()
    client.post.mockRejectedValue({ response: { status: 401, data: { message: 'Invalid username or password' } } })
    renderAppAt('/login')

    await user.type(screen.getByLabelText('Username'), 'admin')
    await user.type(screen.getByLabelText('Password'), 'wrong')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByText('Invalid username or password')).toBeTruthy()
    expect(screen.getByRole('heading', { name: 'Sign in' })).toBeTruthy()
    expect(localStorage.getItem('feetracker.session')).toBeNull()
  })

  it('signing in saves the session and opens the dashboard', async () => {
    const user = userEvent.setup()
    client.post.mockResolvedValue({ data: { token: 'a.b.c', username: 'admin', role: 'ADMIN' } })
    renderAppAt('/login')

    await user.type(screen.getByLabelText('Username'), '  admin  ')   // surrounding spaces are trimmed
    await user.type(screen.getByLabelText('Password'), 'admin123')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(client.post).toHaveBeenCalledWith('/auth/login', { username: 'admin', password: 'admin123' })
    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeTruthy()
    expect(JSON.parse(localStorage.getItem('feetracker.session')).username).toBe('admin')
  })

  it('after signing in you are taken back to the page you first asked for', async () => {
    const user = userEvent.setup()
    client.post.mockResolvedValue({ data: { token: 'a.b.c', username: 'admin', role: 'ADMIN' } })
    renderAppAt('/batches')   // not logged in, so this redirects to /login first

    await user.type(await screen.findByLabelText('Username'), 'admin')
    await user.type(screen.getByLabelText('Password'), 'admin123')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('heading', { name: 'Batches' })).toBeTruthy()
  })

  it('someone who is already signed in does not see the login page', async () => {
    loginAsAdmin()
    renderAppAt('/login')

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeTruthy()
    expect(screen.queryByRole('heading', { name: 'Sign in' })).toBeNull()
  })
})
