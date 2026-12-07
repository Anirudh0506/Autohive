import type { AuthResponse, User } from '@/types/api'

export const testUser: User = {
  id: '11111111-1111-1111-1111-111111111111',
  email: 'asha@example.com',
  phone: '+919876543210',
  fullName: 'Asha Rao',
  photoUrl: null,
  city: null,
  businessName: null,
  gstin: null,
  roles: ['CUSTOMER'],
  emailVerified: false,
  phoneVerified: false,
  dealerStatus: 'NONE',
  partnerStatus: 'NONE',
  status: 'ACTIVE',
  createdAt: '2025-01-01T00:00:00Z',
}

export const authResponse = (overrides: Partial<AuthResponse> = {}): { success: true; data: AuthResponse } => ({
  success: true,
  data: { accessToken: 'access-1', tokenType: 'Bearer', expiresIn: 900, user: testUser, ...overrides },
})

export const apiError = (code: string, message: string, details: { field: string; message: string }[] = []) => ({
  success: false,
  error: { code, message, details },
})
