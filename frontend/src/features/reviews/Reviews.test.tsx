import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { describe, expect, it } from 'vitest'
import { Stars } from '@/components/ui/Stars'
import { renderRoutes } from '@/test/renderWithProviders'
import { server } from '@/test/server'
import { render } from '@testing-library/react'
import { ReviewForm } from './ReviewForm'
import { ReviewsSection } from './ReviewsSection'
describe('Stars', () => {
  it('describes the rating to screen readers', () => {
    render(<Stars value={4.5} />)
    expect(screen.getByRole('img', { name: '4.5 out of 5 stars' })).toBeInTheDocument()
  })
})
describe('ReviewsSection', () => {
  it('says so when there are no reviews yet', async () => {
    server.use(http.get('*/api/v1/rentals/r1/reviews', () => HttpResponse.json({ success: true, data: { average: null, count: 0, items: [] } })))
    renderRoutes([{ path: '/', element: <ReviewsSection rentalId="r1" /> }])
    expect(await screen.findByText(/No reviews yet/)).toBeInTheDocument()
  })
  it('shows the average, the count and each comment', async () => {
    server.use(http.get('*/api/v1/rentals/r1/reviews', () => HttpResponse.json({ success: true, data: { average: 4.5, count: 2, items: [{ id: 'a', rating: 5, comment: 'Spotless car', reviewer: 'Asha R.', createdAt: '2026-12-01T10:00:00Z' }] } })))
    renderRoutes([{ path: '/', element: <ReviewsSection rentalId="r1" /> }])
    expect(await screen.findByText('from 2 reviews')).toBeInTheDocument()
    expect(screen.getByText('Spotless car')).toBeInTheDocument()
    expect(screen.getByText('Asha R.')).toBeInTheDocument()
  })
})
describe('ReviewForm', () => {
  it('cannot be submitted without a rating, then sends the rating and comment', async () => {
    let sent: unknown = null
    server.use(
      http.get('*/api/v1/bookings/b1/review', () => HttpResponse.json({ success: true, data: null })),
      http.post('*/api/v1/bookings/b1/review', async ({ request }) => { sent = await request.json(); return HttpResponse.json({ success: true, data: { id: 'r', rating: 4, comment: 'Nice', reviewer: 'X', createdAt: '2026-12-01T10:00:00Z' } }, { status: 201 }) }),
    )
    renderRoutes([{ path: '/', element: <ReviewForm bookingId="b1" rentalId="r1" /> }])
    const submit = await screen.findByRole('button', { name: 'Submit review' })
    expect(submit).toBeDisabled()
    await userEvent.click(screen.getByRole('radio', { name: '4 stars' }))
    await userEvent.type(screen.getByLabelText(/Comment/), 'Nice')
    await userEvent.click(submit)
    await screen.findByRole('button', { name: 'Submit review' })
    expect(sent).toEqual({ rating: 4, comment: 'Nice' })
  })
  it('shows an existing review instead of the form', async () => {
    server.use(http.get('*/api/v1/bookings/b1/review', () => HttpResponse.json({ success: true, data: { id: 'r', rating: 5, comment: 'Loved it', reviewer: 'X', createdAt: '2026-12-01T10:00:00Z' } })))
    renderRoutes([{ path: '/', element: <ReviewForm bookingId="b1" rentalId="r1" /> }])
    expect(await screen.findByText('Your review')).toBeInTheDocument()
    expect(screen.getByText('Loved it')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Submit review' })).not.toBeInTheDocument()
  })
})
