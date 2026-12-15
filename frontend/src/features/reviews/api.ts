import { get, post } from '@/services/apiClient'
export interface Review { id: string; rating: number; comment: string | null; reviewer: string; createdAt: string }
export interface ReviewSummary { average: number | null; count: number; items: Review[] }
export const reviewsApi = {
  forRental: (rentalId: string) => get<ReviewSummary>(`/rentals/${rentalId}/reviews`),
  mine: (bookingId: string) => get<Review | null>(`/bookings/${bookingId}/review`),
  create: (bookingId: string, body: { rating: number; comment?: string }) => post<Review>(`/bookings/${bookingId}/review`, body),
}
