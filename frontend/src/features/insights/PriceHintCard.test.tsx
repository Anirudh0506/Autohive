import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import { PriceHintCard } from './PriceHintCard'
const hint = (over = {}) => ({ available: true, comparables: 5, low: 450000, median: 520000, high: 600000, basedOnDemoData: false, note: 'Asking prices of 5 similar cars. This is not a valuation.', ...over })
describe('PriceHintCard', () => {
  it('shows the range and how many cars it is based on, and lets the seller adopt the middle value', async () => {
    server.use(http.get('*/api/v1/insights/price-hint', () => HttpResponse.json({ success: true, data: hint() })))
    const onUse = vi.fn()
    renderRoutes([{ path: '/', element: <PriceHintCard modelId="m1" year={2019} onUse={onUse} /> }])
    expect(await screen.findByText('₹4,50,000 to ₹6,00,000')).toBeInTheDocument()
    expect(screen.getByText(/from 5 similar cars/)).toBeInTheDocument()
    expect(screen.getByText(/not a valuation/)).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /Use ₹5,20,000/ }))
    expect(onUse).toHaveBeenCalledWith(520000)
  })
  it('gives no number when there is too little data', async () => {
    server.use(http.get('*/api/v1/insights/price-hint', () => HttpResponse.json({ success: true, data: hint({ available: false, comparables: 1, low: null, median: null, high: null, note: 'Not enough similar cars on AutoHive yet to suggest a price.' }) })))
    renderRoutes([{ path: '/', element: <PriceHintCard modelId="m1" year={2019} onUse={() => {}} /> }])
    expect(await screen.findByText(/Not enough similar cars/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Use/ })).not.toBeInTheDocument()
  })
  it('does not ask the server until a model and year are chosen', () => {
    let called = false
    server.use(http.get('*/api/v1/insights/price-hint', () => { called = true; return HttpResponse.json({ success: true, data: hint() }) }))
    renderRoutes([{ path: '/', element: <PriceHintCard onUse={() => {}} /> }])
    expect(called).toBe(false)
  })
})
