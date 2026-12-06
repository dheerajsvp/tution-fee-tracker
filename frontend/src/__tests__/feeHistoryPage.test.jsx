import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import * as studentsApi from '../api/students'
import { loginAsAdmin, renderAppAt } from './helpers'

vi.mock('../api/students', () => ({ getFeeHistory: vi.fn(), listStudents: vi.fn() }))

// Aarav: October paid in full, November Science paid in two parts (700 + 300 of 1200)
const aarav = {
  studentId: 1, studentName: 'Aarav Sharma', active: true, totalDue: 2700, totalPaid: 2500, totalOutstanding: 200,
  dues: [
    {
      dueId: 11, month: '2026-10', batchId: 1, batchName: 'Maths Class 10', amount: 1500, paid: 1500, outstanding: 0,
      status: 'PAID', dueDate: '2026-10-10', overdue: false,
      payments: [{ paymentId: 1, receiptNumber: 'RCP-000001', amount: 1500, paidOn: '2026-10-05', mode: 'UPI' }],
    },
    {
      dueId: 2, month: '2026-11', batchId: 2, batchName: 'Science Class 9', amount: 1200, paid: 1000, outstanding: 200,
      status: 'PARTIAL', dueDate: '2026-11-10', overdue: true,
      payments: [
        { paymentId: 3, receiptNumber: 'RCP-000003', amount: 700, paidOn: '2026-11-04', mode: 'CASH' },
        { paymentId: 4, receiptNumber: 'RCP-000004', amount: 300, paidOn: '2026-11-18', mode: 'CASH' },
      ],
    },
  ],
}

describe('student fee history page', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    loginAsAdmin()
  })

  it('shows the totals and every due with its payments, oldest month first', async () => {
    studentsApi.getFeeHistory.mockResolvedValue(aarav)
    renderAppAt('/students/1/history')

    expect(await screen.findByRole('heading', { name: 'Fee history: Aarav Sharma' })).toBeTruthy()
    expect(studentsApi.getFeeHistory).toHaveBeenCalledWith('1')

    const headings = screen.getAllByRole('heading', { level: 2 }).map((heading) => heading.textContent)
    expect(headings).toEqual(['October 2026 · Maths Class 10', 'November 2026 · Science Class 9'])

    // the November Science due: two partial payments, 200 left, and it is overdue
    const november = screen.getByRole('region', { name: 'November 2026 Science Class 9' })
    expect(within(november).getByText('RCP-000003')).toBeTruthy()
    expect(within(november).getByText('RCP-000004')).toBeTruthy()
    expect(within(november).getByText('Partial')).toBeTruthy()
    expect(within(november).getByText('Overdue')).toBeTruthy()
  })

  it('offers Record payment only on dues that still have something to pay', async () => {
    studentsApi.getFeeHistory.mockResolvedValue(aarav)
    renderAppAt('/students/1/history')
    await screen.findByRole('heading', { name: 'Fee history: Aarav Sharma' })

    const links = screen.getAllByRole('link', { name: 'Record payment' })
    expect(links).toHaveLength(1)   // October is paid in full, so only November has the link
    expect(links[0].getAttribute('href')).toBe('/payments/new?dueId=2')
  })

  it('links each payment to its receipt', async () => {
    studentsApi.getFeeHistory.mockResolvedValue(aarav)
    renderAppAt('/students/1/history')
    await screen.findByRole('heading', { name: 'Fee history: Aarav Sharma' })

    expect(screen.getByRole('link', { name: 'RCP-000004' }).getAttribute('href')).toBe('/receipts/4')
  })

  it('says so when a student has no dues yet', async () => {
    studentsApi.getFeeHistory.mockResolvedValue({
      studentId: 9, studentName: 'New Kid', active: true, totalDue: 0, totalPaid: 0, totalOutstanding: 0, dues: [],
    })
    renderAppAt('/students/9/history')

    expect(await screen.findByText('No dues yet')).toBeTruthy()
  })

  it('marks an inactive student but still shows their history', async () => {
    studentsApi.getFeeHistory.mockResolvedValue({ ...aarav, studentName: 'Neha Joshi', active: false })
    renderAppAt('/students/8/history')

    expect(await screen.findByRole('heading', { name: 'Fee history: Neha Joshi' })).toBeTruthy()
    expect(screen.getByText('Inactive')).toBeTruthy()
    expect(screen.getByText('RCP-000003')).toBeTruthy()
  })

  it("shows the server's message when the student does not exist", async () => {
    studentsApi.getFeeHistory.mockRejectedValue({ response: { data: { message: 'Student not found: 999' } } })
    renderAppAt('/students/999/history')

    expect(await screen.findByText('Student not found: 999')).toBeTruthy()
  })

  it('opens from the History link on the Students page', async () => {
    const user = userEvent.setup()
    studentsApi.listStudents.mockResolvedValue({
      content: [{ id: 1, name: 'Aarav Sharma', parentName: 'Rajesh', parentPhone: '9876500001', parentEmail: null, active: true, batches: [] }],
      page: 0, size: 10, totalElements: 1, totalPages: 1,
    })
    studentsApi.getFeeHistory.mockResolvedValue(aarav)
    renderAppAt('/students')

    await user.click(await screen.findByRole('link', { name: 'History' }))

    expect(await screen.findByRole('heading', { name: 'Fee history: Aarav Sharma' })).toBeTruthy()
    expect(studentsApi.getFeeHistory).toHaveBeenCalledWith('1')
  })
})
