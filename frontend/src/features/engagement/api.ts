import axios from 'axios'
import { get, http, patch, post } from '@/services/apiClient'
import type { ApiEnvelope } from '@/types/api'
import type { ListingStatus } from '@/types/listing'
import type {
  FavouriteItem, ListingRequest, MyEnquiry, MyTestDrive, SellerDashboard, SellerEnquiry, SellerListing, SellerTestDrive, TestDriveStatus, UploadSlot,
} from '@/types/sell'

const noContent = async (p: Promise<unknown>) => { await p }

export const engagementApi = {
  favouriteIds: () => get<string[]>('/favourites/ids'),
  favourites: () => get<FavouriteItem[]>('/favourites'),
  addFavourite: (id: string) => noContent(http.put(`/favourites/${id}`)),
  removeFavourite: (id: string) => noContent(http.delete(`/favourites/${id}`)),
  enquire: (id: string, body: { message?: string; kind: 'ENQUIRY' | 'CALLBACK' }) => post<MyEnquiry>(`/listings/${id}/enquiries`, body),
  requestTestDrive: (id: string, body: { preferredAt: string; note?: string }) => post<MyTestDrive>(`/listings/${id}/test-drives`, body),
  myEnquiries: () => get<MyEnquiry[]>('/me/enquiries'),
  myTestDrives: () => get<MyTestDrive[]>('/me/test-drives'),
  cancelTestDrive: (id: string) => post<MyTestDrive>(`/me/test-drives/${id}/cancel`),
}

export const sellApi = {
  dashboard: () => get<SellerDashboard>('/seller/dashboard'),
  list: async (status?: ListingStatus) => {
    const res = await http.get<ApiEnvelope<SellerListing[]>>('/seller/listings', { params: { status, size: 50 } })
    return res.data.data
  },
  get: (id: string) => get<SellerListing>(`/seller/listings/${id}`),
  create: (body: ListingRequest) => post<SellerListing>('/seller/listings', body),
  update: async (id: string, body: ListingRequest) => (await http.put<ApiEnvelope<SellerListing>>(`/seller/listings/${id}`, body)).data.data,
  submit: (id: string) => post<SellerListing>(`/seller/listings/${id}/submit`),
  pause: (id: string) => post<SellerListing>(`/seller/listings/${id}/pause`),
  resume: (id: string) => post<SellerListing>(`/seller/listings/${id}/resume`),
  markSold: (id: string) => post<SellerListing>(`/seller/listings/${id}/mark-sold`),
  deactivate: (id: string) => post<SellerListing>(`/seller/listings/${id}/deactivate`),
  enquiries: () => get<SellerEnquiry[]>('/seller/enquiries'),
  reply: (id: string, reply: string) => post<SellerEnquiry>(`/seller/enquiries/${id}/reply`, { reply }),
  testDrives: () => get<SellerTestDrive[]>('/seller/test-drives'),
  decideTestDrive: (id: string, status: TestDriveStatus, note?: string) => patch<void>(`/seller/test-drives/${id}`, { status, note }),

  /** Upload photos: presign, PUT each file straight to storage (no auth header), then confirm so the server validates them. */
  async uploadPhotos(listingId: string, files: File[], kind: 'EXTERIOR' | 'INTERIOR', onProgress?: (fraction: number) => void): Promise<SellerListing> {
    const slots = await post<UploadSlot[]>(`/seller/listings/${listingId}/images/upload-urls`, {
      files: files.map((f) => ({ contentType: f.type, sizeBytes: f.size })),
    })
    let done = 0
    await Promise.all(
      slots.map((slot, i) =>
        axios.put(slot.url, files[i], { headers: { 'Content-Type': slot.contentType }, withCredentials: false }).then(() => {
          done += 1
          onProgress?.(done / slots.length)
        }),
      ),
    )
    return post<SellerListing>(`/seller/listings/${listingId}/images/confirm`, { images: slots.map((s) => ({ key: s.key, kind })) })
  },
  deletePhoto: async (listingId: string, imageId: string) => (await http.delete<ApiEnvelope<SellerListing>>(`/seller/listings/${listingId}/images/${imageId}`)).data.data,
  reorderPhotos: async (listingId: string, imageIds: string[]) => (await http.put<ApiEnvelope<SellerListing>>(`/seller/listings/${listingId}/images/order`, { imageIds })).data.data,
}

export const adminListingsApi = {
  queue: async (status = 'PENDING_REVIEW') => (await http.get<ApiEnvelope<import('@/types/listing').ListingSummary[]>>('/admin/listings', { params: { status, size: 50 } })).data.data,
  detail: (id: string) => get<import('@/types/listing').ListingDetail>(`/admin/listings/${id}`),
  approve: (id: string) => post(`/admin/listings/${id}/approve`),
  reject: (id: string, reason: string) => post(`/admin/listings/${id}/reject`, { reason }),
}
