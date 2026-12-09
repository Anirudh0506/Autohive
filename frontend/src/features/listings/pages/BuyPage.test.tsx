import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { listing, page } from '@/test/listings'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import BuyPage from './BuyPage'

const brands = http.get('*/api/v1/catalogue/brands', () => HttpResponse.json({ success: true, data: [{ id: 'b1', name: 'Hyundai', slug: 'hyundai', popular: true, listingCount: 6 }, { id: 'b2', name: 'Kia', slug: 'kia', popular: true, listingCount: 3 }] }))
const cities = http.get('*/api/v1/catalogue/cities', () => HttpResponse.json({ success: true, data: [{ city: 'Delhi', count: 5 }, { city: 'Pune', count: 3 }] }))

describe('BuyPage', () => {
  it('shows cards from the API with price, specs and the demo / representative-photo labels', async () => {
    server.use(brands, cities, http.get('*/api/v1/listings', () => HttpResponse.json(page([listing()], 1))))
    renderRoutes([{ path: '/buy', element: <BuyPage /> }], ['/buy'])
    const card = await screen.findByRole('link', { name: /2021 Hyundai Creta SX Petrol MT, ₹12.9 lakh/ })
    expect(within(card).getByText('Hyundai Creta')).toBeInTheDocument()
    expect(within(card).getByText('Demo')).toBeInTheDocument()
    expect(within(card).getByText('Representative photo')).toBeInTheDocument()
    expect(within(card).getByText(/29,000 km/i)).toBeInTheDocument()
    expect(screen.getByText('1 car found')).toBeInTheDocument()
  })

  it('reads filters from the URL, sends them to the API and shows removable chips', async () => {
    let seen = ''
    server.use(brands, cities, http.get('*/api/v1/listings', ({ request }) => { seen = new URL(request.url).search; return HttpResponse.json(page([listing()], 1)) }))
    renderRoutes([{ path: '/buy', element: <BuyPage /> }], ['/buy?city=Delhi&brand=hyundai&fuel=PETROL&maxPrice=1500000'])
    await screen.findByText('1 car found')
    for (const part of ['city=Delhi', 'brand=hyundai', 'fuel=PETROL', 'maxPrice=1500000', 'size=12']) expect(seen).toContain(part)
    expect(screen.getByText('Used cars in Delhi')).toBeInTheDocument()
    const chips = screen.getByLabelText('Active filters')
    expect(within(chips).getByText('Petrol')).toBeInTheDocument()
    expect(within(chips).getByText('Up to ₹15 lakh')).toBeInTheDocument()
  })

  it('removing a chip re-queries without that filter', async () => {
    const queries: string[] = []
    server.use(brands, cities, http.get('*/api/v1/listings', ({ request }) => { queries.push(new URL(request.url).search); return HttpResponse.json(page([listing()], 1)) }))
    renderRoutes([{ path: '/buy', element: <BuyPage /> }], ['/buy?fuel=PETROL'])
    await screen.findByText('1 car found')
    await userEvent.click(screen.getByRole('button', { name: /Remove filter Petrol/ }))
    await waitFor(() => expect(queries.at(-1)).not.toContain('fuel='))
  })

  it('shows an empty state with a way back when nothing matches', async () => {
    server.use(brands, cities, http.get('*/api/v1/listings', () => HttpResponse.json(page([], 0))))
    renderRoutes([{ path: '/buy', element: <BuyPage /> }], ['/buy?minPrice=9000000'])
    expect(await screen.findByText('No cars match these filters')).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: 'Clear all filters' }).length).toBeGreaterThan(0)
  })

  it('shows a retryable error when the API fails', async () => {
    server.use(brands, cities, http.get('*/api/v1/listings', () => HttpResponse.json({ success: false, error: { code: 'INTERNAL_ERROR', message: 'Something went wrong. Please try again.' } }, { status: 500 })))
    renderRoutes([{ path: '/buy', element: <BuyPage /> }], ['/buy'])
    expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong')
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })
})
