import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import { NotificationBell } from './NotificationBell'
const item = (over = {}) => ({ id: 'n1', type: 'BOOKING_CONFIRMED', title: 'Booking confirmed', body: 'Your Swift is booked.', link: '/account/bookings/b1', read: false, createdAt: new Date().toISOString(), ...over })
const routes = [{ path: '/', element: <NotificationBell /> }, { path: '/account/bookings/:id', element: <h1>Booking page</h1> }]
describe('NotificationBell', () => {
  it('shows the unread count in its accessible name', async () => {
    server.use(http.get('*/api/v1/notifications/unread-count', () => HttpResponse.json({ success: true, data: { unread: 3 } })))
    renderRoutes(routes)
    expect(await screen.findByRole('button', { name: 'Notifications, 3 unread' })).toBeInTheDocument()
  })
  it('opens the list, marks one read and follows its link', async () => {
    let readId = ''
    server.use(
      http.get('*/api/v1/notifications/unread-count', () => HttpResponse.json({ success: true, data: { unread: 1 } })),
      http.get('*/api/v1/notifications', () => HttpResponse.json({ success: true, data: { items: [item()], unread: 1 } })),
      http.post('*/api/v1/notifications/n1/read', () => { readId = 'n1'; return new HttpResponse(null, { status: 204 }) }),
    )
    renderRoutes(routes)
    await userEvent.click(await screen.findByRole('button', { name: /Notifications/ }))
    await userEvent.click(await screen.findByRole('button', { name: /Booking confirmed/ }))
    expect(await screen.findByRole('heading', { name: 'Booking page' })).toBeInTheDocument()
    await waitFor(() => expect(readId).toBe('n1'))
  })
  it('explains an empty inbox and disables mark-all-read', async () => {
    server.use(
      http.get('*/api/v1/notifications/unread-count', () => HttpResponse.json({ success: true, data: { unread: 0 } })),
      http.get('*/api/v1/notifications', () => HttpResponse.json({ success: true, data: { items: [], unread: 0 } })),
    )
    renderRoutes(routes)
    await userEvent.click(await screen.findByRole('button', { name: 'Notifications' }))
    expect(await screen.findByText(/Nothing yet/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Mark all read' })).toBeDisabled()
  })
})
