import { z } from 'zod'

const INDIAN_MOBILE = /^(?:\+91|91|0)?[6-9]\d{9}$/

export const phoneSchema = z
  .string()
  .trim()
  .min(1, 'Mobile number is required')
  .refine((v) => INDIAN_MOBILE.test(v.replace(/[\s\-()]/g, '')), 'Enter a valid 10-digit Indian mobile number')

export const passwordSchema = z
  .string()
  .min(8, 'Use at least 8 characters')
  .max(72, 'Use at most 72 characters')
  .refine((v) => /[a-z]/.test(v), 'Include a lower-case letter')
  .refine((v) => /[A-Z]/.test(v), 'Include an upper-case letter')
  .refine((v) => /\d/.test(v), 'Include a digit')

export const emailSchema = z.string().trim().min(1, 'Email is required').email('Enter a valid email address').max(254)

export const otpSchema = z.string().trim().regex(/^\d{6}$/, 'Enter the 6-digit code')

export const GSTIN = /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/
