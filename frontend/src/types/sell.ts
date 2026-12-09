import type { ImageDto, ListingStatus, ListingSummary, TrustFact } from './listing'

export interface ListingStats { views: number; favourites: number; enquiries: number; testDrives: number }

export interface SellerListing {
  summary: ListingSummary
  status: ListingStatus
  rejectReason: string | null
  registrationNumber: string
  variantId: string
  modelSlug: string
  registrationYear: number
  colour: string | null
  description: string | null
  conditionNotes: string | null
  images: ImageDto[]
  trust: TrustFact[]
  stats: ListingStats
  createdAt: string
  demo: boolean
}

export interface ListingRequest {
  variantId: string
  registrationNumber: string
  manufactureYear: number
  registrationYear: number
  kmDriven: number
  ownersCount: number
  colour?: string
  city: string
  locality?: string
  askingPrice: number
  description?: string
  conditionNotes?: string
  facts?: Record<string, string>
}

export interface SellerDashboard {
  active: number; pendingReview: number; drafts: number; paused: number; rejected: number; sold: number
  totalViews: number; favouritesReceived: number; newEnquiries: number; pendingTestDrives: number
}

export interface ListingRef { id: string; title: string; cover: ImageDto | null }

export interface SellerEnquiry {
  id: string; listing: ListingRef; buyerName: string; contactPhone: string; kind: 'ENQUIRY' | 'CALLBACK'; message: string | null
  status: 'NEW' | 'RESPONDED' | 'CLOSED'; reply: string | null; createdAt: string; repliedAt: string | null
}

export type TestDriveStatus = 'REQUESTED' | 'ACCEPTED' | 'DECLINED' | 'COMPLETED' | 'CANCELLED'

export interface SellerTestDrive {
  id: string; listing: ListingRef; buyerName: string; contactPhone: string; preferredAt: string; note: string | null
  status: TestDriveStatus; sellerNote: string | null; createdAt: string
}

export interface MyEnquiry {
  id: string; listing: ListingRef; kind: 'ENQUIRY' | 'CALLBACK'; message: string | null; status: 'NEW' | 'RESPONDED' | 'CLOSED'
  reply: string | null; createdAt: string; repliedAt: string | null
}

export interface MyTestDrive {
  id: string; listing: ListingRef; preferredAt: string; note: string | null; status: TestDriveStatus; sellerNote: string | null; createdAt: string
}

export interface FavouriteItem { listing: ListingSummary; priceAtSave: number; savedAt: string; priceDropped: boolean }

export interface UploadSlot { url: string; key: string; contentType: string; contentLength: number; expiresInSeconds: number }
