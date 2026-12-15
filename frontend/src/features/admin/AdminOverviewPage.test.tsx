import { screen } from '@testing-library/react'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import AdminOverviewPage from './AdminOverviewPage'
const data = (over = {}) => ({
  users: { total: 12, last7Days: 3 }, saleListings: { ACTIVE: 4 }, rentalListings: { ACTIVE: 2 }, bookings: { CONFIRMED: 1 },
  money: { collected: 7596, refunded: 0, netHeld: 7596, platformFees: 150, paidBookings: 1, simulated: true },
  needsAttention: { saleListingsToReview: 2, rentalsToVerify: 0, partnerApplications: 0, hostRequestsWaiting: 1 },
  bookingsPerDay: Array.from({ length: 14 }, (_, i) => ({ date: `2026-12-${String(i + 1).padStart(2, '0')}`, count: i === 13 ? 2 : 0 })), ...over,
})
describe('AdminOverviewPage', () => {
  it('links work that needs attention and labels simulated money as test data', async () => {
    server.use(http.get('*/api/v1/admin/overview', () => HttpResponse.json({ success: true, data: data() })))
    renderRoutes([{ path: '/', element: <AdminOverviewPage /> }, { path: '/admin/listings', element: <h1>Listings</h1> }])
    expect(await screen.findByRole('link', { name: /2 Car listings to review/ })).toHaveAttribute('href', '/admin/listings')
    expect(screen.getByText(/test data and no real money moved/)).toBeInTheDocument()
    expect(screen.getAllByText('₹7,596')).toHaveLength(2)
  })
  it('does not claim simulated money when none was simulated', async () => {
    server.use(http.get('*/api/v1/admin/overview', () => HttpResponse.json({ success: true, data: data({ money: { collected: 0, refunded: 0, netHeld: 0, platformFees: 0, paidBookings: 0, simulated: false } }) })))
    renderRoutes([{ path: '/', element: <AdminOverviewPage /> }])
    expect(await screen.findByText('Platform overview')).toBeInTheDocument()
    expect(screen.queryByText(/test data/)).not.toBeInTheDocument()
  })
})
