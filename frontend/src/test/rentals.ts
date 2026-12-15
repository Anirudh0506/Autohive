import type { Booking, Quote, RentalDetail, RentalSummary } from '@/types/rental'

export const quote = (over: Partial<Quote> = {}): Quote => ({
  startAt: '2030-01-10T10:00:00Z', endAt: '2030-01-11T10:00:00Z', hours: 24, days: 1, pricingBasis: 'DAILY', baseAmount: 2000, discountAmount: 0, rentalCharge: 2000,
  platformFee: 200, gstAmount: 396, depositAmount: 5000, totalAmount: 7596, kmAllowance: 250, excessKmRate: 9, gstRatePercent: 18, platformFeePercent: 10, ...over,
})

export const rentalSummary = (over: Partial<RentalSummary> = {}): RentalSummary => ({
  id: 'r1', title: 'Maruti Suzuki Swift ZXi AMT Petrol', brand: 'Maruti Suzuki', model: 'Swift', bodyType: 'HATCHBACK', fuel: 'PETROL', transmission: 'AUTOMATIC', seats: 5, year: 2022, city: 'Hyderabad',
  dailyPrice: 2000, hourlyPrice: 150, securityDeposit: 5000, kmAllowancePerDay: 250, bookingMode: 'INSTANT', featured: false, demo: true,
  cover: { id: 'i1', url: 'https://img/1.jpg', thumbUrl: 'https://img/1t.jpg', kind: 'EXTERIOR', representative: true, attribution: null },
  partner: { id: 'p1', name: 'Zippy Drive Rentals (demo)', type: 'BUSINESS', demo: true }, ratingAvg: null, reviewCount: 0, ...over,
})

export const rentalDetail = (over: Partial<RentalDetail> = {}): RentalDetail => ({
  summary: rentalSummary(), description: 'A tidy hatchback.', excessKmRate: 9, fuelPolicy: 'Return with the same fuel level', insuranceInfo: 'Comprehensive insurance included', pickupInstructions: 'Meet at the gate.',
  minDurationHours: 4, maxDurationDays: 30, minNoticeHours: 2, weeklyDiscountPct: 10,
  cancellationTiers: [{ minHoursBeforePickup: 48, refundPercent: 100 }, { minHoursBeforePickup: 24, refundPercent: 50 }, { minHoursBeforePickup: 0, refundPercent: 0 }],
  locations: [
    { id: 'l1', name: 'Gachibowli Metro', address: 'Gachibowli', city: 'Hyderabad', pickup: true, dropoff: true },
    { id: 'l2', name: 'Airport car park', address: 'Shamshabad', city: 'Hyderabad', pickup: false, dropoff: true },
  ],
  images: [], specs: { engineCc: 1197, mileageKmpl: 22, powerPs: 82, seats: 5, safetyFeatures: [], features: [] }, colour: 'White', ...over,
})

export const booking = (over: Partial<Booking> = {}): Booking => ({
  id: 'b1', ref: 'AHXYZ12345', status: 'PAYMENT_PENDING',
  rental: { id: 'r1', title: 'Maruti Suzuki Swift ZXi AMT Petrol', city: 'Hyderabad', cover: null, partnerName: 'Zippy Drive Rentals (demo)', bookingMode: 'INSTANT' },
  pickup: { id: 'l1', name: 'Gachibowli Metro', address: 'Gachibowli', city: 'Hyderabad', pickup: true, dropoff: true },
  dropoff: { id: 'l2', name: 'Airport car park', address: 'Shamshabad', city: 'Hyderabad', pickup: false, dropoff: true },
  startAt: '2030-01-10T10:00:00Z', endAt: '2030-01-11T10:00:00Z', holdExpiresAt: new Date(Date.now() + 8 * 60_000).toISOString(), quote: quote(),
  driverName: null, driverPhone: null, licenceProvided: false, termsAccepted: false, cancelReason: null, refundAmount: null, createdAt: '2030-01-01T00:00:00Z',
  paymentMode: null, paid: false, receiptNo: null, odometerStart: null, odometerEnd: null, ...over,
})
