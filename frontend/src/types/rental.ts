import type { Attribution, BodyType, FuelType, ImageDto, Transmission } from './listing'

export interface RentalLocation { id: string; name: string; address: string; city: string; pickup: boolean; dropoff: boolean }

export interface RentalSummary {
  id: string
  title: string
  brand: string
  model: string
  bodyType: BodyType
  fuel: FuelType
  transmission: Transmission
  seats: number
  year: number
  city: string
  dailyPrice: number
  hourlyPrice: number | null
  securityDeposit: number
  kmAllowancePerDay: number
  bookingMode: 'INSTANT' | 'APPROVAL'
  featured: boolean
  demo: boolean
  cover: ImageDto | null
  partner: { id: string | null; name: string; type: 'INDIVIDUAL' | 'BUSINESS'; demo: boolean }
  ratingAvg: number | null
  reviewCount: number
}

export interface RentalDetail {
  summary: RentalSummary
  description: string | null
  excessKmRate: number
  fuelPolicy: string
  insuranceInfo: string | null
  pickupInstructions: string | null
  minDurationHours: number
  maxDurationDays: number
  minNoticeHours: number
  weeklyDiscountPct: number
  cancellationTiers: { minHoursBeforePickup: number; refundPercent: number }[]
  locations: RentalLocation[]
  images: ImageDto[]
  specs: { engineCc: number | null; mileageKmpl: number | null; powerPs: number | null; seats: number; safetyFeatures: string[]; features: string[] }
  colour: string | null
  attributionNote?: Attribution | null
}

export interface Quote {
  startAt: string
  endAt: string
  hours: number
  days: number
  pricingBasis: string
  baseAmount: number
  discountAmount: number
  platformFee: number
  gstAmount: number
  depositAmount: number
  totalAmount: number
  rentalCharge: number
  kmAllowance: number
  excessKmRate: number
  gstRatePercent: number
  platformFeePercent: number
}

export type BookingStatus = 'PENDING' | 'PAYMENT_PENDING' | 'CONFIRMED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED'

export interface Booking {
  id: string
  ref: string
  status: BookingStatus
  rental: { id: string; title: string; city: string; cover: ImageDto | null; partnerName: string; bookingMode: 'INSTANT' | 'APPROVAL' }
  pickup: RentalLocation
  dropoff: RentalLocation
  startAt: string
  endAt: string
  holdExpiresAt: string | null
  quote: Quote
  driverName: string | null
  driverPhone: string | null
  licenceProvided: boolean
  termsAccepted: boolean
  cancelReason: string | null
  refundAmount: number | null
  createdAt: string
  paymentMode: string | null
  paid: boolean
  receiptNo: string | null
  odometerStart: number | null
  odometerEnd: number | null
  renter?: { name: string; phone: string }
}

export interface CancellationPreview {
  eligible: boolean
  hoursBeforePickup: number
  refundPercent: number
  refundAmount: number
  depositRefund: number
  note: string
}

export interface UnavailableRange { from: string; to: string; reason: 'BLACKOUT' | 'BOOKED' }

export interface RentalFilters {
  city?: string
  from?: string
  to?: string
  category?: string[]
  fuel?: string[]
  transmission?: string[]
  seats?: number
  minPrice?: number
  maxPrice?: number
  sort?: 'relevance' | 'price_asc' | 'price_desc'
  page?: number
}

export interface PartnerRental {
  summary: RentalSummary
  status: 'DRAFT' | 'PENDING_VERIFICATION' | 'ACTIVE' | 'PAUSED' | 'REJECTED'
  rejectReason: string | null
  registrationNumber: string
  variantId: string
  modelSlug: string
  manufactureYear: number
  kmDriven: number
  colour: string | null
  weeklyDiscountPct: number
  fuelPolicy: string
  minDurationHours: number
  maxDurationDays: number
  minNoticeHours: number
  excessKmRate: number
  insuranceInfo: string | null
  pickupInstructions: string | null
  description: string | null
  locations: RentalLocation[]
  images: import('./listing').ImageDto[]
  documents: { id: string; type: string; status: string; rejectReason: string | null }[]
  blackouts: { id: string; from: string; to: string; reason: string; note: string | null }[]
  demo: boolean
}

export interface RentalRequestBody {
  variantId: string
  registrationNumber: string
  manufactureYear: number
  kmDriven: number
  colour?: string
  city: string
  dailyPrice: number
  hourlyPrice?: number
  weeklyDiscountPct?: number
  securityDeposit: number
  kmAllowancePerDay: number
  excessKmRate: number
  fuelPolicy?: string
  minDurationHours: number
  maxDurationDays: number
  minNoticeHours: number
  bookingMode: 'INSTANT' | 'APPROVAL'
  insuranceInfo?: string
  pickupInstructions?: string
  description?: string
  locations: { name: string; address: string; pickup: boolean; dropoff: boolean }[]
}

export interface PartnerDashboardData {
  active: number; pendingVerification: number; drafts: number; pendingRequests: number; upcoming: number; ongoing: number; completed: number
  earningsCompleted: number; earningsUpcoming: number
}

export interface PaymentView { id: string; bookingId: string; gateway: string; simulated: boolean; orderId: string; amount: number; currency: string; status: string; receiptNo: string | null }

export interface Receipt {
  receiptNo: string; bookingRef: string; paidAt: string; rentalTitle: string; partnerName: string; renterName: string; startAt: string; endAt: string
  quote: Quote; amountPaid: number; refundAmount: number | null; paymentMode: string; notice: string
}
