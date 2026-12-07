import { describe, expect, it } from 'vitest'
import { registerSchema } from '@/features/authentication/schemas'
import { passwordSchema, phoneSchema } from './validation'

describe('phoneSchema', () => {
  it.each(['9876543210', '+91 98765 43210', '09876543210', '91-9876543210'])('accepts %s', (v) => {
    expect(phoneSchema.safeParse(v).success).toBe(true)
  })
  it.each(['5876543210', '12345', 'abcdefghij', '+1 9876543210', ''])('rejects %s', (v) => {
    expect(phoneSchema.safeParse(v).success).toBe(false)
  })
})

describe('passwordSchema', () => {
  it('accepts a strong password', () => expect(passwordSchema.safeParse('Str0ngPassw0rd').success).toBe(true))
  it.each(['short1A', 'alllowercase1', 'ALLUPPERCASE1', 'NoDigitsHere'])('rejects %s', (v) => {
    expect(passwordSchema.safeParse(v).success).toBe(false)
  })
})

describe('registerSchema', () => {
  const valid = { fullName: 'Asha Rao', email: 'asha@example.com', phone: '9876543210', password: 'Str0ngPassw0rd', confirmPassword: 'Str0ngPassw0rd' }
  it('accepts valid input', () => expect(registerSchema.safeParse(valid).success).toBe(true))
  it('flags mismatched confirmation on the confirm field', () => {
    const r = registerSchema.safeParse({ ...valid, confirmPassword: 'different' })
    expect(r.success).toBe(false)
    if (!r.success) expect(r.error.issues[0].path).toEqual(['confirmPassword'])
  })
})
