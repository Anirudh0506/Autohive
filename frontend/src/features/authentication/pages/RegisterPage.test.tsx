import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { apiError, authResponse } from '@/test/fixtures'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import RegisterPage from './RegisterPage'

const routes = [
  { path: '/register', element: <RegisterPage /> },
  { path: '/account', element: <h1>Account home</h1> },
]

async function fill(overrides: Partial<Record<string, string>> = {}) {
  const v = { name: 'Asha Rao', email: 'asha@example.com', phone: '9876543210', pw: 'Str0ngPassw0rd', confirm: 'Str0ngPassw0rd', ...overrides }
  await userEvent.type(screen.getByLabelText('Full name'), v.name)
  await userEvent.type(screen.getByLabelText('Email'), v.email)
  await userEvent.type(screen.getByLabelText('Mobile number'), v.phone)
  await userEvent.type(screen.getByLabelText('Password'), v.pw)
  await userEvent.type(screen.getByLabelText('Confirm password'), v.confirm)
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
}

describe('RegisterPage', () => {
  it('validates fields on the client', async () => {
    renderRoutes(routes, ['/register'])
    await fill({ email: 'not-an-email', phone: '12345', pw: 'weakpass', confirm: 'other' })
    expect(await screen.findByText('Enter a valid email address')).toBeInTheDocument()
    expect(screen.getByText('Enter a valid 10-digit Indian mobile number')).toBeInTheDocument()
    expect(screen.getByText('Include an upper-case letter')).toBeInTheDocument()
    expect(screen.getByText('Passwords do not match')).toBeInTheDocument()
  })

  it('creates the account without sending confirmPassword and goes to the account page', async () => {
    let body: Record<string, unknown> = {}
    server.use(
      http.post('*/api/v1/auth/register', async ({ request }) => {
        body = (await request.json()) as Record<string, unknown>
        return HttpResponse.json(authResponse(), { status: 201 })
      }),
    )
    renderRoutes(routes, ['/register'])
    await fill()
    expect(await screen.findByRole('heading', { name: 'Account home' })).toBeInTheDocument()
    expect(body).toEqual({ fullName: 'Asha Rao', email: 'asha@example.com', phone: '9876543210', password: 'Str0ngPassw0rd' })
  })

  it('shows a conflict from the server', async () => {
    server.use(http.post('*/api/v1/auth/register', () => HttpResponse.json(apiError('CONFLICT', 'An account with this email already exists'), { status: 409 })))
    renderRoutes(routes, ['/register'])
    await fill()
    expect(await screen.findByRole('alert')).toHaveTextContent('An account with this email already exists')
  })

  it('maps server field errors onto the matching input', async () => {
    server.use(
      http.post('*/api/v1/auth/register', () =>
        HttpResponse.json(apiError('VALIDATION_FAILED', 'Validation failed', [{ field: 'phone', message: 'Enter a valid 10-digit Indian mobile number' }]), { status: 400 }),
      ),
    )
    renderRoutes(routes, ['/register'])
    await fill()
    expect(await screen.findByText('Enter a valid 10-digit Indian mobile number')).toBeInTheDocument()
    expect(screen.getByLabelText('Mobile number')).toHaveAttribute('aria-invalid', 'true')
  })
})
