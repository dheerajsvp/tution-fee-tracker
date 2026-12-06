import { fireEvent, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import * as batchesApi from '../api/batches'
import * as reportsApi from '../api/reports'
import * as studentsApi from '../api/students'
import { currentMonth } from '../utils/format'
import { loginAsAdmin, renderAppAt } from './helpers'

vi.mock('../api/reports', () => ({ getDashboard: vi.fn(), getPendingDues: vi.fn(), getMonthsWithDues: vi.fn(),
  getDashboardByBatch: vi.fn() }))
vi.mock('../api/batches', () => ({ listBatches: vi.fn() }))
vi.mock('../api/students', () => ({ listStudents: vi.fn() }))

// The seed's November: 13,200 due, 6,400 collected, 6,800 pending
const november = { month: '2026-11', totalDue: 13200, collected: 6400, pending: 6800 }

// November split by batch (server order: most pending first)
const novemberBatches = [
  { batchId: 1, batchName: 'Maths Grade 10', totalDue: 8000, collected: 2000, pending: 6000 },
  { batchId: 2, batchName: 'Science Grade 9', totalDue: 5200, collected: 5200, pending: 0 },
]

describe('dashboard page', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    loginAsAdmin()
    reportsApi.getMonthsWithDues.mockResolvedValue([])   // by default: no month has dues
    reportsApi.getDashboard.mockResolvedValue(november)
    reportsApi.getDashboardByBatch.mockResolvedValue(novemberBatches)
    reportsApi.getPendingDues.mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
    batchesApi.listBatches.mockResolvedValue({ content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
    studentsApi.listStudents.mockResolvedValue({ content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
  })

  it('is the home page after login and asks for the current month by default', async () => {
    renderAppAt('/')

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeTruthy()
    await screen.findByText(/Total due/)   // the totals appear once the list of months has loaded
    expect(reportsApi.getDashboard).toHaveBeenCalledWith(currentMonth())   // no month has dues here, so it is this month
  })

  it('shows total due, collected and pending, and the percentage collected', async () => {
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    expect(await screen.findByText(/13,200\.00/)).toBeTruthy()
    expect(screen.getByText(/6,400\.00/)).toBeTruthy()
    expect(screen.getByText(/6,800\.00/)).toBeTruthy()
    expect(screen.getByText('48% collected')).toBeTruthy()   // 6400 / 13200
    expect(screen.getByRole('progressbar', { name: /Share of the month/ }).getAttribute('aria-valuenow')).toBe('48')
    expect(reportsApi.getDashboard).toHaveBeenLastCalledWith('2026-11')
  })

  it('asks for the new month when the month picker changes', async () => {
    renderAppAt('/')
    await screen.findByRole('heading', { name: 'Dashboard' })

    fireEvent.change(screen.getByLabelText('Month'), { target: { value: '2026-10' } })

    await screen.findByText(/Total due/)
    expect(reportsApi.getDashboard).toHaveBeenLastCalledWith('2026-10')
  })

  it('a month with no dues shows zeros and a way to generate them', async () => {
    reportsApi.getDashboard.mockResolvedValue({ month: '2026-12', totalDue: 0, collected: 0, pending: 0 })
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-12' } })

    expect(await screen.findByText('No dues for December 2026')).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Generate dues' }).getAttribute('href')).toBe('/dues/generate')
    expect(screen.queryAllByRole('progressbar')).toHaveLength(0)
  })

  it('says so when every due of the month is collected', async () => {
    reportsApi.getDashboard.mockResolvedValue({ month: '2026-10', totalDue: 1500, collected: 1500, pending: 0 })
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-10' } })

    expect(await screen.findByText('All dues for October 2026 have been collected.')).toBeTruthy()
    expect(screen.getByText('100% collected')).toBeTruthy()
    expect(screen.queryByRole('link', { name: /View pending dues/ })).toBeNull()
  })

  it('the pending link opens the pending dues list already filtered to that month', async () => {
    const user = userEvent.setup()
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    await user.click(await screen.findByRole('link', { name: 'View pending dues for November 2026' }))

    expect(await screen.findByRole('heading', { name: 'Pending dues' })).toBeTruthy()
    expect(reportsApi.getPendingDues).toHaveBeenCalledWith(expect.objectContaining({ month: '2026-11' }))
    expect(screen.getByLabelText('Month').value).toBe('2026-11')
  })

  it("shows the server's message when the totals cannot be loaded", async () => {
    reportsApi.getDashboard.mockRejectedValue({ response: { data: { message: 'Invalid value for parameter \'month\'' } } })
    renderAppAt('/')

    expect(await screen.findByText("Invalid value for parameter 'month'")).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Retry' })).toBeTruthy()
  })

  it('clearing the month asks for one instead of calling the server', async () => {
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '' } })

    expect(await screen.findByText('Choose a month to see its totals.')).toBeTruthy()
  })

  it('opens on the newest month that has dues, not on an empty current month', async () => {
    reportsApi.getMonthsWithDues.mockResolvedValue(['2026-11', '2026-10'])
    renderAppAt('/')

    expect(await screen.findByText(/13,200\.00/)).toBeTruthy()
    expect(reportsApi.getDashboard).toHaveBeenCalledTimes(1)
    expect(reportsApi.getDashboard).toHaveBeenCalledWith('2026-11')
    expect(screen.getByLabelText('Month').value).toBe('2026-11')
  })

  it('offers the months with dues as one-click shortcuts', async () => {
    const user = userEvent.setup()
    reportsApi.getMonthsWithDues.mockResolvedValue(['2026-11', '2026-10'])
    renderAppAt('/')
    await screen.findByText(/13,200\.00/)

    await user.click(screen.getByRole('button', { name: 'October 2026' }))

    expect(reportsApi.getDashboard).toHaveBeenLastCalledWith('2026-10')
    expect(screen.getByRole('button', { name: 'October 2026' }).getAttribute('aria-pressed')).toBe('true')
    expect(screen.getByLabelText('Month').value).toBe('2026-10')
  })

  it('falls back to the current month if the list of months cannot be loaded', async () => {
    reportsApi.getMonthsWithDues.mockRejectedValue({ response: { data: { message: 'boom' } } })
    renderAppAt('/')

    expect(await screen.findByText(/Total due/)).toBeTruthy()
    expect(reportsApi.getDashboard).toHaveBeenCalledWith(currentMonth())
  })

  it('shows fees by batch: pending amount and percent collected for each batch', async () => {
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    expect(await screen.findByRole('heading', { name: 'Fees by batch' })).toBeTruthy()
    expect(reportsApi.getDashboardByBatch).toHaveBeenLastCalledWith('2026-11')
    expect(await screen.findByText('Maths Grade 10')).toBeTruthy()
    expect(screen.getByText(/6,000\.00 pending/)).toBeTruthy()
    expect(screen.getByRole('progressbar', { name: 'Maths Grade 10: share collected' }).getAttribute('aria-valuenow')).toBe('25')   // 2000 / 8000
  })

  it('a fully paid batch says so and is not a link', async () => {
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    expect(await screen.findByText(/Fully paid/)).toBeTruthy()
    expect(screen.queryByRole('link', { name: 'Science Grade 9' })).toBeNull()
    expect(screen.getByRole('progressbar', { name: 'Science Grade 9: share collected' }).getAttribute('aria-valuenow')).toBe('100')
  })

  it('a batch that owes money opens the pending report for that month and batch', async () => {
    const user = userEvent.setup()
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    await user.click(await screen.findByRole('link', { name: 'Maths Grade 10' }))

    expect(await screen.findByRole('heading', { name: 'Pending dues' })).toBeTruthy()
    expect(reportsApi.getPendingDues).toHaveBeenCalledWith(expect.objectContaining({ month: '2026-11', batchId: '1' }))
  })

  it('a failed batch breakdown shows its own error and keeps the totals visible', async () => {
    reportsApi.getDashboardByBatch.mockRejectedValue({ response: { data: { message: 'Batches unavailable' } } })
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-11' } })

    expect(await screen.findByText('Batches unavailable')).toBeTruthy()
    expect(screen.getByText(/13,200\.00/)).toBeTruthy()
  })

  it('does not ask for the batch breakdown when the month has no dues', async () => {
    reportsApi.getDashboard.mockResolvedValue({ month: '2026-12', totalDue: 0, collected: 0, pending: 0 })
    renderAppAt('/')
    fireEvent.change(await screen.findByLabelText('Month'), { target: { value: '2026-12' } })

    await screen.findByText('No dues for December 2026')
    expect(screen.queryByRole('heading', { name: 'Fees by batch' })).toBeNull()
    expect(reportsApi.getDashboardByBatch).not.toHaveBeenCalledWith('2026-12')
  })
})

