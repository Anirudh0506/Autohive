import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { testUser } from '@/test/fixtures'
import { page } from '@/test/listings'
import { booking, quote, rentalDetail, rentalSummary } from '@/test/rentals'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import RentDetailPage from './RentDetailPage'
import RentPage from './RentPage'

describe('RentPage', () => {
  it('sends the chosen dates to the API and carries them to the car page', async () => {
    let seen = ''
    server.use(http.get('*/api/v1/rentals', ({ request }) => { seen = new URL(request.url).search; return HttpResponse.json(page([rentalSummary()] as never, 1)) }))
    const from = new Date(Date.now() + 2 * 86_400_000).toISOString()
    const to = new Date(Date.now() + 3 * 86_400_000).toISOString()
    renderRoutes([{ path: '/rent', element: <RentPage /> }], [`/rent?city=Hyderabad&from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`])
    const card = await screen.findByRole('link', { name: /Swift.*₹2,000 per day/ })
    expect(seen).toContain('city=Hyderabad')
    expect(seen).toContain('from=')
    expect(card.getAttribute('href')).toContain('from=')
    expect(screen.getByText('1 car available')).toBeInTheDocument()
    expect(screen.getByText('Instant booking')).toBeInTheDocument()
  })

  it('without dates it says availability is not yet applied', async () => {
    server.use(http.get('*/api/v1/rentals', () => HttpResponse.json(page([rentalSummary()] as never, 1))))
    renderRoutes([{ path: '/rent', element: <RentPage /> }], ['/rent'])
    expect(await screen.findByText('1 car listed')).toBeInTheDocument()
    expect(screen.getByText(/Pick pickup and return times/)).toBeInTheDocument()
  })

  it('refuses a return time before pickup', async () => {
    server.use(http.get('*/api/v1/rentals', () => HttpResponse.json(page([] as never, 0))))
    renderRoutes([{ path: '/rent', element: <RentPage /> }], ['/rent'])
    await userEvent.type(screen.getByLabelText('Pickup'), '2031-05-10T10:00')
    await userEvent.type(screen.getByLabelText('Return'), '2031-05-09T10:00')
    await userEvent.click(screen.getByRole('button', { name: 'Search' }))
    expect(await screen.findByText('Return time must be after pickup time')).toBeInTheDocument()
  })

  it('explains an empty result and offers to clear filters', async () => {
    server.use(http.get('*/api/v1/rentals', () => HttpResponse.json(page([] as never, 0))))
    renderRoutes([{ path: '/rent', element: <RentPage /> }], ['/rent?fuel=DIESEL'])
    expect(await screen.findByText('No cars are free for these dates')).toBeInTheDocument()
  })
})

describe('RentDetailPage', () => {
  const routes = [{ path: '/rent/:id', element: <RentDetailPage /> }, { path: '/checkout/:id', element: <h1>Checkout page</h1> }, { path: '/login', element: <h1>Login page</h1> }]
  const url = `/rent/r1?from=${encodeURIComponent('2030-01-10T10:00:00Z')}&to=${encodeURIComponent('2030-01-11T10:00:00Z')}`

  const handlers = (extra: Parameters<typeof server.use> = [] as never) => server.use(
    ...(extra as []),
    http.get('*/api/v1/rentals/r1', () => HttpResponse.json({ success: true, data: rentalDetail() })),
    http.get('*/api/v1/rentals/r1/availability', () => HttpResponse.json({ success: true, data: [{ from: '2030-02-01T00:00:00Z', to: '2030-02-03T00:00:00Z', reason: 'BOOKED' }] })),
    http.get('*/api/v1/rentals/r1/reviews', () => HttpResponse.json({ success: true, data: { average: null, count: 0, items: [] } })),
    http.post('*/api/v1/rentals/r1/quote', () => HttpResponse.json({ success: true, data: quote() })),
  )

  it('shows terms, cancellation tiers, taken dates and the server-computed price', async () => {
    handlers()
    renderRoutes(routes, [url])
    expect(await screen.findByRole('heading', { name: /Maruti Suzuki Swift/ })).toBeInTheDocument()
    expect(await screen.findByLabelText('Price breakdown')).toHaveTextContent('₹7,596')
    expect(screen.getByText(/48 hours or more before pickup/)).toBeInTheDocument()
    expect(screen.getByText(/50% of the rental charge back/)).toBeInTheDocument()
    expect(screen.getByText('Booked')).toBeInTheDocument()
    expect(screen.getByText(/Demo listing/)).toBeInTheDocument()
  })

  it('sends anonymous visitors to sign in rather than creating a booking', async () => {
    handlers()
    useAuthStore.getState().clear()
    renderRoutes(routes, [url])
    await userEvent.click(await screen.findByRole('button', { name: 'Reserve this car' }))
    expect(await screen.findByRole('heading', { name: 'Login page' })).toBeInTheDocument()
  })

  it('reserves with the chosen window and points, then goes to checkout', async () => {
    let body: Record<string, string> = {}
    handlers([http.post('*/api/v1/bookings', async ({ request }) => { body = (await request.json()) as Record<string, string>; return HttpResponse.json({ success: true, data: booking() }, { status: 201 }) })] as never)
    useAuthStore.getState().setSession('t', testUser)
    renderRoutes(routes, [url])
    await userEvent.click(await screen.findByRole('button', { name: 'Reserve this car' }))
    expect(await screen.findByRole('heading', { name: 'Checkout page' })).toBeInTheDocument()
    expect(body).toMatchObject({ rentalId: 'r1', startAt: '2030-01-10T10:00:00Z', endAt: '2030-01-11T10:00:00Z', pickupLocationId: 'l1', dropLocationId: 'l1' })
  })

  it('tells the renter plainly when the car was just taken', async () => {
    handlers([http.post('*/api/v1/bookings', () => HttpResponse.json({ success: false, error: { code: 'VEHICLE_UNAVAILABLE', message: 'Sorry, this car was just booked for those dates.' } }, { status: 409 }))] as never)
    useAuthStore.getState().setSession('t', testUser)
    renderRoutes(routes, [url])
    await userEvent.click(await screen.findByRole('button', { name: 'Reserve this car' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('just booked for those dates')
  })

  it('only offers drop-off points as drop-offs and pickup points as pickups', async () => {
    handlers()
    renderRoutes(routes, [url])
    const pickup = await screen.findByLabelText('Pickup point')
    expect(within(pickup).getAllByRole('option').map((o) => o.textContent)).toEqual(['Gachibowli Metro'])
    expect(within(screen.getByLabelText('Drop-off point')).getAllByRole('option')).toHaveLength(2)
  })

  it('shows the server validation message when the dates break the rules', async () => {
    handlers([http.post('*/api/v1/rentals/r1/quote', () => HttpResponse.json({ success: false, error: { code: 'VALIDATION_FAILED', message: 'Please check the rental dates', details: [{ field: 'endAt', message: 'Minimum rental is 4 hours' }] } }, { status: 400 }))] as never)
    renderRoutes(routes, [url])
    expect(await screen.findByText('Minimum rental is 4 hours')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByRole('button', { name: 'Reserve this car' })).toBeDisabled())
  })
})
