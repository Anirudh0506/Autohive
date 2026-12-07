import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { apiError, authResponse } from '@/test/fixtures'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import LoginPage from './LoginPage'

const routes = [
  { path: '/login', element: <LoginPage /> },
  { path: '/account', element: <h1>Account home</h1> },
]

describe('LoginPage', () => {
  it('shows validation errors without calling the API', async () => {
    renderRoutes(routes, ['/login'])
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Enter your email or mobile number')).toBeInTheDocument()
    expect(screen.getByText('Enter your password')).toBeInTheDocument()
  })

  it('signs in, stores the session in memory and navigates to the account page', async () => {
    server.use(http.post('*/api/v1/auth/login', () => HttpResponse.json(authResponse())))
    renderRoutes(routes, ['/login'])
    await userEvent.type(screen.getByLabelText('Email or mobile number'), 'asha@example.com')
    await userEvent.type(screen.getByLabelText('Password'), 'Str0ngPassw0rd')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('heading', { name: 'Account home' })).toBeInTheDocument()
    expect(useAuthStore.getState()).toMatchObject({ status: 'authenticated', accessToken: 'access-1' })
    // Tokens live in memory only. (Guarded: some Node versions expose a non-functional global localStorage.)
    for (const store of [window.localStorage, window.sessionStorage]) {
      if (store && typeof store.length === 'number') expect(store.length).toBe(0)
    }
  })

  it('shows the server error for bad credentials and stays on the page', async () => {
    server.use(http.post('*/api/v1/auth/login', () => HttpResponse.json(apiError('INVALID_CREDENTIALS', 'Incorrect email/mobile or password'), { status: 401 })))
    renderRoutes(routes, ['/login'])
    await userEvent.type(screen.getByLabelText('Email or mobile number'), 'asha@example.com')
    await userEvent.type(screen.getByLabelText('Password'), 'wrong')
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Incorrect email/mobile or password')
    expect(useAuthStore.getState().status).not.toBe('authenticated')
  })

  it('walks through the OTP flow: request a code, then verify', async () => {
    let requested = false
    server.use(
      http.post('*/api/v1/auth/otp/login/request', () => {
        requested = true
        return HttpResponse.json({ success: true }, { status: 202 })
      }),
      http.post('*/api/v1/auth/otp/login/verify', async ({ request }) => {
        const body = (await request.json()) as { phone: string; otp: string }
        return body.otp === '123456' ? HttpResponse.json(authResponse()) : HttpResponse.json(apiError('INVALID_OTP', 'The code is incorrect or has expired.'), { status: 400 })
      }),
    )
    renderRoutes(routes, ['/login'])
    await userEvent.click(screen.getByRole('tab', { name: 'Mobile OTP' }))
    await userEvent.type(screen.getByLabelText('Mobile number'), '9876543210')
    await userEvent.click(screen.getByRole('button', { name: 'Send code' }))
    await waitFor(() => expect(requested).toBe(true))

    await userEvent.type(await screen.findByLabelText('6-digit code'), '000000')
    await userEvent.click(screen.getByRole('button', { name: 'Verify and sign in' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('incorrect or has expired')

    await userEvent.clear(screen.getByLabelText('6-digit code'))
    await userEvent.type(screen.getByLabelText('6-digit code'), '123456')
    await userEvent.click(screen.getByRole('button', { name: 'Verify and sign in' }))
    expect(await screen.findByRole('heading', { name: 'Account home' })).toBeInTheDocument()
  })
})
