import { z } from 'zod'
import type { ListingRequest, SellerListing } from '@/types/sell'

const THIS_YEAR = new Date().getFullYear()
const REG = /^[A-Za-z]{2}[ -]?[0-9]{1,2}[ -]?[A-Za-z]{0,3}[ -]?[0-9]{4}$/

/** Strings in, because inputs produce strings. Numbers are coerced and range-checked here, mirroring the server rules. */
export const sellSchema = z
  .object({
    registrationNumber: z.string().trim().regex(REG, 'Enter a valid registration number, e.g. TS09AB1234'),
    brandSlug: z.string().min(1, 'Choose a brand'),
    modelId: z.string().min(1, 'Choose a model'),
    variantId: z.string().min(1, 'Choose a variant'),
    manufactureYear: z.coerce.number({ invalid_type_error: 'Choose the year' }).int().min(1990, 'Year must be 1990 or later').max(THIS_YEAR, 'Year cannot be in the future'),
    registrationYear: z.coerce.number({ invalid_type_error: 'Choose the year' }).int().min(1990, 'Choose the registration year').max(THIS_YEAR, 'Year cannot be in the future'),
    kmDriven: z.coerce.number({ invalid_type_error: 'Enter the kilometres driven' }).int().min(0, 'Cannot be negative').max(1_000_000, 'That looks too high'),
    colour: z.string().trim().max(40).optional(),
    ownersCount: z.coerce.number().int().min(1).max(9),
    accident: z.enum(['NONE', 'MINOR', 'MAJOR', 'UNKNOWN']),
    accidentNotes: z.string().trim().max(250).optional(),
    insurance: z.string().trim().max(300).optional(),
    puc: z.string().trim().max(300).optional(),
    service: z.string().trim().max(300).optional(),
    askingPrice: z.coerce.number({ invalid_type_error: 'Enter your asking price' }).min(10_000, 'Price must be at least ₹10,000').max(500_000_000),
    city: z.string().trim().min(1, 'Choose the city').max(60),
    locality: z.string().trim().max(80).optional(),
    description: z.string().trim().max(4000).optional(),
    conditionNotes: z.string().trim().max(1000).optional(),
  })
  .refine((v) => v.registrationYear >= v.manufactureYear, { path: ['registrationYear'], message: 'Registration year cannot be before the manufacturing year' })
  .refine((v) => v.accident === 'NONE' || v.accident === 'UNKNOWN' || !!v.accidentNotes, { path: ['accidentNotes'], message: 'Briefly describe the damage or repair' })

export type SellForm = z.infer<typeof sellSchema>
export type SellFormInput = z.input<typeof sellSchema>

export const STEP_FIELDS: (keyof SellFormInput)[][] = [
  ['registrationNumber'],
  ['brandSlug', 'modelId', 'variantId', 'manufactureYear'],
  ['kmDriven', 'colour'],
  ['ownersCount', 'registrationYear', 'accident', 'accidentNotes', 'insurance', 'puc', 'service'],
  ['askingPrice', 'city', 'locality'],
  [],
  ['description', 'conditionNotes'],
  [],
]

export const STEP_TITLES = ['Registration', 'Vehicle', 'Usage', 'Ownership and papers', 'Price and location', 'Photos', 'Description', 'Review and submit']

const NO_ACCIDENT = 'No accident declared by the seller'

export function toRequest(v: SellForm): ListingRequest {
  const facts: Record<string, string> = {}
  if (v.accident === 'NONE') facts.ACCIDENT_DISCLOSURE = NO_ACCIDENT
  if (v.accident === 'MINOR') facts.ACCIDENT_DISCLOSURE = `Minor accident or repair declared by the seller: ${v.accidentNotes}`
  if (v.accident === 'MAJOR') facts.ACCIDENT_DISCLOSURE = `Major accident declared by the seller: ${v.accidentNotes}`
  if (v.insurance) facts.INSURANCE = v.insurance
  if (v.puc) facts.PUC = v.puc
  if (v.service) facts.SERVICE_HISTORY = v.service
  return {
    variantId: v.variantId,
    registrationNumber: v.registrationNumber.trim(),
    manufactureYear: v.manufactureYear,
    registrationYear: v.registrationYear,
    kmDriven: v.kmDriven,
    ownersCount: v.ownersCount,
    colour: v.colour || undefined,
    city: v.city,
    locality: v.locality || undefined,
    askingPrice: v.askingPrice,
    description: v.description || undefined,
    conditionNotes: v.conditionNotes || undefined,
    facts,
  }
}

/** Prefill the wizard from a saved draft. modelId is resolved by the caller once the model list is loaded. */
export function fromListing(l: SellerListing): Partial<SellFormInput> {
  const fact = (k: string) => l.trust.find((t) => t.key === k)?.value ?? ''
  const acc = fact('ACCIDENT_DISCLOSURE')
  const accident: SellFormInput['accident'] = !acc ? 'UNKNOWN' : acc.startsWith('No accident') ? 'NONE' : acc.startsWith('Major') ? 'MAJOR' : 'MINOR'
  return {
    registrationNumber: l.registrationNumber,
    brandSlug: l.summary.brandSlug,
    variantId: l.variantId,
    manufactureYear: l.summary.year,
    registrationYear: l.registrationYear,
    kmDriven: l.summary.km,
    colour: l.colour ?? '',
    ownersCount: l.summary.owners,
    accident,
    accidentNotes: acc.includes(': ') ? acc.split(': ').slice(1).join(': ') : '',
    insurance: fact('INSURANCE'),
    puc: fact('PUC'),
    service: fact('SERVICE_HISTORY'),
    askingPrice: l.summary.price,
    city: l.summary.city,
    locality: l.summary.locality ?? '',
    description: l.description ?? '',
    conditionNotes: l.conditionNotes ?? '',
  }
}
