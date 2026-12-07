import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { testUser } from '@/test/fixtures'
import { renderRoutes } from '@/test/renderWithProviders'
import { GuestOnly, RequireAuth, RequireRole } from './guards'

const routes = [
  { path: '/login', element: <h1>Login page</h1> },
  { element: <GuestOnly />, children: [{ path: '/register', element: <h1>Register page</h1> }] },
  {
    element: <RequireAuth />,
    children: [
      { path: '/account', element: <h1>Account page</h1> },
      { element: <RequireRole roles={['SELLER']} />, children: [{ path: '/seller', element: <h1>Seller page</h1> }] },
    ],
  },
]

describe('route guards', () => {
  it('sends anonymous visitors to login', async () => {
    useAuthStore.getState().clear()
    renderRoutes(routes, ['/account'])
    expect(await screen.findByRole('heading', { name: 'Login page' })).toBeInTheDocument()
  })

  it('shows a loading state, not a redirect, while the session is being restored', () => {
    renderRoutes(routes, ['/account'])
    expect(screen.getByRole('status')).toHaveTextContent('Checking your session')
  })

  it('lets authenticated users through and bounces them off guest-only pages', async () => {
    useAuthStore.getState().setSession('t', testUser)
    renderRoutes(routes, ['/register'])
    expect(await screen.findByRole('heading', { name: 'Account page' })).toBeInTheDocument()
  })

  it('redirects users without the required role', async () => {
    useAuthStore.getState().setSession('t', testUser)
    renderRoutes(routes, ['/seller'])
    expect(await screen.findByRole('heading', { name: 'Account page' })).toBeInTheDocument()
  })

  it('allows users with the role', async () => {
    useAuthStore.getState().setSession('t', { ...testUser, roles: ['CUSTOMER', 'SELLER'] })
    renderRoutes(routes, ['/seller'])
    expect(await screen.findByRole('heading', { name: 'Seller page' })).toBeInTheDocument()
  })
})
