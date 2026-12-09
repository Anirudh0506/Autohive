import { describe, expect, it } from 'vitest'
import { fromListing, sellSchema, toRequest, type SellFormInput } from './schema'
import type { SellerListing } from '@/types/sell'
import { listing } from '@/test/listings'

const valid: SellFormInput = {
  registrationNumber: 'TS09AB1234', brandSlug: 'hyundai', modelId: 'm1', variantId: 'v1', manufactureYear: 2021, registrationYear: 2021,
  kmDriven: 29000, colour: 'Black', ownersCount: 1, accident: 'NONE', insurance: 'Comprehensive until March', askingPrice: 1290000, city: 'Delhi',
}

describe('sell form schema', () => {
  it('accepts a complete form and coerces numeric strings', () => {
    const r = sellSchema.safeParse({ ...valid, kmDriven: '29000', askingPrice: '1290000', manufactureYear: '2021', registrationYear: '2021', ownersCount: '1' })
    expect(r.success).toBe(true)
    if (r.success) expect(r.data.kmDriven).toBe(29000)
  })

  it.each([
    ['registrationNumber', 'ABC', 'registration number'],
    ['kmDriven', -1, 'negative'],
    ['askingPrice', 500, 'too cheap'],
    ['manufactureYear', 1980, 'too old'],
    ['manufactureYear', new Date().getFullYear() + 1, 'future'],
    ['city', '', 'missing city'],
  ])('rejects %s=%s (%s)', (field, value, _why) => {
    const r = sellSchema.safeParse({ ...valid, [field]: value })
    expect(r.success).toBe(false)
    if (!r.success) expect(r.error.issues.some((i) => i.path[0] === field)).toBe(true)
  })

  it('requires the registration year not to precede the manufacturing year', () => {
    const r = sellSchema.safeParse({ ...valid, manufactureYear: 2021, registrationYear: 2019 })
    expect(r.success).toBe(false)
    if (!r.success) expect(r.error.issues[0].path).toEqual(['registrationYear'])
  })

  it('asks for details when an accident is declared', () => {
    expect(sellSchema.safeParse({ ...valid, accident: 'MINOR' }).success).toBe(false)
    expect(sellSchema.safeParse({ ...valid, accident: 'MINOR', accidentNotes: 'Bumper repaint' }).success).toBe(true)
  })
})

describe('toRequest', () => {
  it('maps accident choices to explicit seller statements and omits blanks', () => {
    const f = sellSchema.parse({ ...valid, accident: 'MINOR', accidentNotes: 'Bumper repaint', puc: '' })
    const req = toRequest(f)
    expect(req.facts?.ACCIDENT_DISCLOSURE).toBe('Minor accident or repair declared by the seller: Bumper repaint')
    expect(req.facts?.INSURANCE).toBe('Comprehensive until March')
    expect(req.facts).not.toHaveProperty('PUC')
    expect(toRequest(sellSchema.parse({ ...valid, accident: 'UNKNOWN' })).facts).not.toHaveProperty('ACCIDENT_DISCLOSURE')
    expect(toRequest(sellSchema.parse({ ...valid, accident: 'NONE' })).facts?.ACCIDENT_DISCLOSURE).toBe('No accident declared by the seller')
  })
})

describe('fromListing', () => {
  it('restores the form from a saved draft', () => {
    const l = {
      summary: listing({ year: 2021, km: 29000, owners: 2, price: 1290000, city: 'Delhi', locality: 'Dwarka' }), registrationNumber: 'TS09AB1234', variantId: 'v1', modelSlug: 'creta',
      registrationYear: 2021, colour: 'Black', description: 'Nice', conditionNotes: null,
      trust: [{ key: 'ACCIDENT_DISCLOSURE', label: 'Accident', provenance: 'SELLER_PROVIDED', value: 'Major accident declared by the seller: Front hit' }],
    } as unknown as SellerListing
    const f = fromListing(l)
    expect(f).toMatchObject({ accident: 'MAJOR', accidentNotes: 'Front hit', ownersCount: 2, askingPrice: 1290000, brandSlug: 'hyundai', locality: 'Dwarka' })
  })
})
