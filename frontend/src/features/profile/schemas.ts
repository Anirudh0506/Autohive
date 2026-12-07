import { z } from 'zod'
import { GSTIN, passwordSchema } from '@/utils/validation'

export const profileSchema = z.object({
  fullName: z.string().trim().min(2, 'Enter your full name').max(100),
  city: z.string().trim().max(80).optional(),
  dateOfBirth: z
    .string()
    .optional()
    .refine((v) => !v || new Date(v) < new Date(), 'Date of birth must be in the past'),
})
export type ProfileForm = z.infer<typeof profileSchema>

export const businessSchema = z.object({
  businessName: z.string().trim().min(2, 'Enter your business name').max(150),
  gstin: z
    .string()
    .trim()
    .toUpperCase()
    .optional()
    .refine((v) => !v || GSTIN.test(v), 'Enter a valid 15-character GSTIN'),
})
export type BusinessForm = z.infer<typeof businessSchema>

export const changePasswordSchema = z
  .object({ currentPassword: z.string().min(1, 'Enter your current password'), newPassword: passwordSchema, confirmPassword: z.string() })
  .refine((v) => v.newPassword === v.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })
