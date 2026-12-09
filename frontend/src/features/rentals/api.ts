import axios from 'axios'
import { get, http, post } from '@/services/apiClient'
import type { ApiEnvelope } from '@/types/api'
import type {
  Booking, BookingStatus, CancellationPreview, PartnerDashboardData, PartnerRental, PaymentView, Quote, Receipt, RentalDetail, RentalFilters, RentalRequestBody,
  RentalSummary, UnavailableRange,
} from '@/types/rental'
import type { ListingSummary } from '@/types/listing'
import type { Paged } from '@/features/listings/api'

function params(f: RentalFilters, size: number): URLSearchParams {
  const p = new URLSearchParams()
  const add = (k: string, v: unknown) => { if (v !== undefined && v !== null && v !== '') p.append(k, String(v)) }
  add('city', f.city); add('from', f.from); add('to', f.to); add('seats', f.seats); add('minPrice', f.minPrice); add('maxPrice', f.maxPrice); add('sort', f.sort)
  f.category?.forEach((v) => add('category', v)); f.fuel?.forEach((v) => add('fuel', v)); f.transmission?.forEach((v) => add('transmission', v))
  add('page', f.page ?? 0); add('size', size)
  return p
}

export async function searchRentals(f: RentalFilters, size = 12): Promise<Paged<RentalSummary>> {
  const res = await http.get<ApiEnvelope<RentalSummary[]>>('/rentals', { params: params(f, size) })
  const m = res.data.meta!
  return { items: res.data.data, page: m.page, size: m.size, totalElements: m.totalElements, totalPages: m.totalPages }
}

export const rentalsApi = {
  detail: (id: string) => get<RentalDetail>(`/rentals/${id}`),
  calendar: (id: string) => get<UnavailableRange[]>(`/rentals/${id}/availability`),
  quote: (id: string, startAt: string, endAt: string) => post<Quote>(`/rentals/${id}/quote`, { startAt, endAt }),
}

export const bookingsApi = {
  create: (body: { rentalId: string; startAt: string; endAt: string; pickupLocationId: string; dropLocationId: string }) => post<Booking>('/bookings', body),
  list: () => get<Booking[]>('/bookings'),
  get: (id: string) => get<Booking>(`/bookings/${id}`),
  setDriver: async (id: string, body: { driverName: string; driverPhone: string; licenceNumber: string }) => (await http.put<ApiEnvelope<Booking>>(`/bookings/${id}/driver`, body)).data.data,
  acceptTerms: (id: string) => post<Booking>(`/bookings/${id}/accept-terms`),
  preview: (id: string) => get<CancellationPreview>(`/bookings/${id}/cancellation-preview`),
  cancel: (id: string, reason?: string) => post<Booking>(`/bookings/${id}/cancel`, { reason }),
  receipt: (id: string) => get<Receipt>(`/bookings/${id}/receipt`),

  /** Licence photo goes straight to the PRIVATE bucket. The server checks its content before attaching it. */
  async uploadLicence(id: string, file: File): Promise<Booking> {
    const slot = await post<{ url: string; key: string; contentType: string }>(`/bookings/${id}/licence/upload-url`, { contentType: file.type, sizeBytes: file.size })
    await axios.put(slot.url, file, { headers: { 'Content-Type': slot.contentType }, withCredentials: false })
    return post<Booking>(`/bookings/${id}/licence/confirm`, { key: slot.key })
  },
}

export const paymentsApi = {
  config: () => get<{ gateway: string; simulated: boolean; notice: string }>('/payments/config'),
  initiate: (bookingId: string) => post<PaymentView>('/payments/initiate', { bookingId }),
  /** Development adapter only. The server verifies the generated signature exactly as it would a real gateway's. */
  simulate: (paymentId: string) => post<PaymentView>(`/payments/${paymentId}/dev/simulate`),
}

export const partnerApi = {
  dashboard: () => get<PartnerDashboardData>('/partner/dashboard'),
  list: () => get<PartnerRental[]>('/partner/rentals'),
  get: (id: string) => get<PartnerRental>(`/partner/rentals/${id}`),
  create: (body: RentalRequestBody) => post<PartnerRental>('/partner/rentals', body),
  update: async (id: string, body: RentalRequestBody) => (await http.put<ApiEnvelope<PartnerRental>>(`/partner/rentals/${id}`, body)).data.data,
  submit: (id: string) => post<PartnerRental>(`/partner/rentals/${id}/submit`),
  pause: (id: string) => post<PartnerRental>(`/partner/rentals/${id}/pause`),
  resume: (id: string) => post<PartnerRental>(`/partner/rentals/${id}/resume`),
  addBlackout: (id: string, body: { from: string; to: string; reason: string; note?: string }) => post<PartnerRental>(`/partner/rentals/${id}/blackouts`, body),
  removeBlackout: async (id: string, blackoutId: string) => (await http.delete<ApiEnvelope<PartnerRental>>(`/partner/rentals/${id}/blackouts/${blackoutId}`)).data.data,
  deletePhoto: async (id: string, imageId: string) => (await http.delete<ApiEnvelope<PartnerRental>>(`/partner/rentals/${id}/images/${imageId}`)).data.data,

  async uploadPhotos(id: string, files: File[], kind: 'EXTERIOR' | 'INTERIOR'): Promise<PartnerRental> {
    const slots = await post<{ url: string; key: string; contentType: string }[]>(`/partner/rentals/${id}/images/upload-urls`, { files: files.map((f) => ({ contentType: f.type, sizeBytes: f.size })) })
    await Promise.all(slots.map((s, i) => axios.put(s.url, files[i], { headers: { 'Content-Type': s.contentType }, withCredentials: false })))
    return post<PartnerRental>(`/partner/rentals/${id}/images/confirm`, { images: slots.map((s) => ({ key: s.key, kind })) })
  },
  async uploadDocument(id: string, type: string, file: File): Promise<PartnerRental> {
    const slot = await post<{ url: string; key: string; contentType: string }>(`/partner/rentals/${id}/documents/upload-url`, { type, contentType: file.type, sizeBytes: file.size })
    await axios.put(slot.url, file, { headers: { 'Content-Type': slot.contentType }, withCredentials: false })
    return post<PartnerRental>(`/partner/rentals/${id}/documents/confirm`, { key: slot.key, type })
  },

  bookings: async (status?: BookingStatus) => (await http.get<ApiEnvelope<Booking[]>>('/partner/bookings', { params: { status } })).data.data,
  approve: (id: string) => post<Booking>(`/partner/bookings/${id}/approve`),
  reject: (id: string, reason?: string) => post<Booking>(`/partner/bookings/${id}/reject`, { reason }),
  cancel: (id: string, reason?: string) => post<Booking>(`/partner/bookings/${id}/cancel`, { reason }),
  handover: (id: string, odometer: number) => post<Booking>(`/partner/bookings/${id}/handover`, { odometer }),
  returnCar: (id: string, odometer: number) => post<Booking>(`/partner/bookings/${id}/return`, { odometer }),
  licence: (id: string) => get<{ licenceNumber: string | null; documentUrl: string | null; driverName: string }>(`/partner/bookings/${id}/licence`),
}

export const adminRentalsApi = {
  queue: async () => (await http.get<ApiEnvelope<RentalSummary[]>>('/admin/rentals', { params: { size: 50 } })).data.data,
  detail: (id: string) => get<PartnerRental>(`/admin/rentals/${id}`),
  documentUrl: (id: string, docId: string) => get<{ url: string }>(`/admin/rentals/${id}/documents/${docId}/url`),
  approve: (id: string) => post(`/admin/rentals/${id}/approve`),
  reject: (id: string, reason: string) => post(`/admin/rentals/${id}/reject`, { reason }),
}

export type { ListingSummary }
