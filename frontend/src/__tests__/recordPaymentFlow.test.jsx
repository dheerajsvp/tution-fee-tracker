import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { AppRoutes } from '../App'
import * as batchesApi from '../api/batches'
import * as paymentsApi from '../api/payments'
import * as reportsApi from '../api/reports'
import * as studentsApi from '../api/students'

// The backend is replaced by fakes: these tests are about what the pages do, not about the server.
vi.mock('../api/reports', () => ({ getPendingDues: vi.fn() }))
vi.mock('../api/payments', () => ({ getDue: vi.fn(), recordPayment: vi.fn(), getReceipt: vi.fn() }))
vi.mock('../api/batches', () => ({ listBatches: vi.fn() }))
vi.mock('../api/students', () => ({ listStudents: vi.fn() }))

const base64url = (object) => btoa(JSON.stringify(object)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
const validToken = `${base64url({ alg: 'HS384' })}.${base64url({ sub: 'admin', exp: Math.floor(Date.now() / 1000) + 3600 })}.signature`

const pendingRow = {
  dueId: 5, studentId: 3, studentName: 'Kabir Singh', batchId: 3, batchName: 'Spoken English', month: '2026-11',
  dueDate: '2026-11-10', dueAmount: 800, paid: 0, outstanding: 800, status: 'PENDING', overdue: true,
}

function renderAppAt(url) {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <AppRoutes />
    </MemoryRouter>,
  )
}

describe('from the pending dues list to a recorded payment', () => {
  beforeEach(() => {
    vi.resetAllMocks()   // every test starts with fresh fakes and empty call counts
    localStorage.setItem('feetracker.session', JSON.stringify({ token: validToken, username: 'admin', role: 'ADMIN' }))
    reportsApi.getPendingDues.mockResolvedValue({ content: [pendingRow], page: 0, size: 10, totalElements: 1, totalPages: 1 })
    batchesApi.listBatches.mockResolvedValue({ content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
    studentsApi.listStudents.mockResolvedValue({ content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 })
    paymentsApi.getDue.mockResolvedValue(pendingRow)
  })

  it('clicking Record payment opens the payment page for that due, not the home page', async () => {
    const user = userEvent.setup()
    renderAppAt('/dues/pending')

    await user.click(await screen.findByRole('link', { name: 'Record payment' }))

    // the payment page asked for this exact due, and shows its outstanding balance
    expect(await screen.findByRole('heading', { name: 'Record payment' })).toBeTruthy()
    expect(paymentsApi.getDue).toHaveBeenCalledWith('5')
    expect(await screen.findByText('Kabir Singh')).toBeTruthy()
    expect(screen.queryByText(/Welcome/)).toBeNull()
  })

  it('refuses an empty amount and an amount above the outstanding balance, without calling the server', async () => {
    const user = userEvent.setup()
    renderAppAt('/payments/new?dueId=5')
    await screen.findByText('Kabir Singh')

    await user.click(screen.getByRole('button', { name: 'Record payment' }))
    expect(await screen.findByText('Amount is required')).toBeTruthy()

    await user.type(screen.getByLabelText(/Amount/), '900')   // the due is 800
    await user.click(screen.getByRole('button', { name: 'Record payment' }))
    expect(await screen.findByText(/cannot be more than the outstanding/)).toBeTruthy()

    expect(paymentsApi.recordPayment).not.toHaveBeenCalled()
  })

  it('"Pay the full balance" fills in the exact outstanding amount and the receipt opens after saving', async () => {
    const user = userEvent.setup()
    paymentsApi.recordPayment.mockResolvedValue({ id: 12 })
    paymentsApi.getReceipt.mockResolvedValue({
      receiptNumber: 'RCP-000012', paymentId: 12, studentName: 'Kabir Singh', batchName: 'Spoken English', month: '2026-11',
      amountPaid: 800, mode: 'CASH', paidOn: '2026-12-06', totalDue: 800, paidSoFar: 800, balanceRemaining: 0, status: 'PAID',
    })
    renderAppAt('/payments/new?dueId=5')
    await screen.findByText('Kabir Singh')

    await user.click(screen.getByRole('button', { name: /Pay the full balance/ }))
    expect(screen.getByLabelText(/Amount/).value).toBe('800.00')
    await user.click(screen.getByRole('button', { name: 'Record payment' }))

    expect(paymentsApi.recordPayment).toHaveBeenCalledWith(
      expect.objectContaining({ dueId: 5, amount: 800, mode: 'CASH' }),
    )
    expect(await screen.findByText('RCP-000012')).toBeTruthy()
    expect(screen.getByText('Payment recorded.')).toBeTruthy()
  })

  it("shows the server's message when it rejects the payment, and keeps the form", async () => {
    const user = userEvent.setup()
    paymentsApi.recordPayment.mockRejectedValue({
      response: { data: { message: 'Payment of 600.00 exceeds the outstanding balance of 500.00' } },
    })
    renderAppAt('/payments/new?dueId=5')
    await screen.findByText('Kabir Singh')

    await user.type(screen.getByLabelText(/Amount/), '100')
    await user.click(screen.getByRole('button', { name: 'Record payment' }))

    expect(await screen.findByText('Payment of 600.00 exceeds the outstanding balance of 500.00')).toBeTruthy()
    expect(screen.getByLabelText(/Amount/)).toBeTruthy()   // the form is still there to correct
  })

  it('a fully paid due shows no payment form', async () => {
    paymentsApi.getDue.mockResolvedValue({ ...pendingRow, paid: 800, outstanding: 0, status: 'PAID', overdue: false })
    renderAppAt('/payments/new?dueId=5')

    expect(await screen.findByText(/fully paid/)).toBeTruthy()
    expect(screen.queryByLabelText(/Amount/)).toBeNull()
  })

  it('opening the payment page without a due explains what to do', async () => {
    renderAppAt('/payments/new')

    expect(await screen.findByText('Choose a due first')).toBeTruthy()
    expect(paymentsApi.getDue).not.toHaveBeenCalled()
  })
})

