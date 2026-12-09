export type FuelType = 'PETROL' | 'DIESEL' | 'CNG' | 'ELECTRIC' | 'HYBRID'
export type Transmission = 'MANUAL' | 'AUTOMATIC'
export type BodyType = 'HATCHBACK' | 'SEDAN' | 'SUV' | 'MUV' | 'COUPE' | 'CONVERTIBLE' | 'PICKUP'
export type Provenance = 'VERIFIED' | 'SELLER_PROVIDED' | 'UNAVAILABLE'
export type ListingStatus = 'DRAFT' | 'PENDING_REVIEW' | 'ACTIVE' | 'PAUSED' | 'REJECTED' | 'SOLD' | 'REMOVED'

export interface Attribution {
  author: string | null
  license: string | null
  licenseUrl: string | null
  sourceUrl: string | null
}

export interface ImageDto {
  id: string
  url: string
  thumbUrl: string
  kind: 'EXTERIOR' | 'INTERIOR' | 'OTHER'
  representative: boolean
  attribution: Attribution | null
}

export interface SellerCard {
  id: string | null
  name: string
  type: 'INDIVIDUAL' | 'DEALER'
  demo: boolean
  city: string | null
}

export interface ListingSummary {
  id: string
  title: string
  brand: string
  brandSlug: string
  model: string
  variant: string
  bodyType: BodyType
  year: number
  km: number
  fuel: FuelType
  transmission: Transmission
  owners: number
  city: string
  locality: string | null
  price: number
  publishedAt: string | null
  featured: boolean
  demo: boolean
  cover: ImageDto | null
  seller: SellerCard
  trust: { verified: number; sellerProvided: number }
}

export interface TrustFact {
  key: string
  label: string
  provenance: Provenance
  value: string | null
}

export interface ListingDetail {
  summary: ListingSummary
  description: string | null
  colour: string | null
  registrationRto: string | null
  registrationYear: number
  specs: { engineCc: number | null; mileageKmpl: number | null; powerPs: number | null; seats: number; safetyFeatures: string[]; features: string[] }
  images: ImageDto[]
  trust: TrustFact[]
  conditionNotes: string | null
  viewCount: number
  inspectionScore: number | null
}

export interface Brand { id: string; name: string; slug: string; popular: boolean; listingCount: number }
export interface ModelItem { id: string; name: string; slug: string; bodyType: BodyType }
export interface VariantItem { id: string; name: string; fuel: FuelType; transmission: Transmission; engineCc: number | null; mileageKmpl: number | null; powerPs: number | null; seats: number }
export interface CityCount { city: string; count: number }
export interface BudgetBucket { label: string; min: number; max: number | null; count: number }
export interface Media { url: string; thumbUrl: string; alt: string; attribution: Attribution }

export interface HomeData {
  hero: Media | null
  featured: ListingSummary[]
  recent: ListingSummary[]
  brands: Brand[]
  budgets: BudgetBucket[]
  cities: CityCount[]
  stats: { activeListings: number; rentalListings: number; brands: number; cities: number }
  popularRentals: import('./rental').RentalSummary[]
}

export interface Credit { author: string | null; license: string | null; licenseUrl: string | null; sourceUrl: string | null; subject: string }

export interface ListingFilters {
  q?: string
  brand?: string[]
  model?: string
  minPrice?: number
  maxPrice?: number
  minYear?: number
  maxYear?: number
  maxKm?: number
  fuel?: FuelType[]
  transmission?: Transmission[]
  bodyType?: BodyType[]
  maxOwners?: number
  city?: string
  sort?: 'relevance' | 'price_asc' | 'price_desc' | 'newest'
  page?: number
}
