export type Role = 'CUSTOMER' | 'SELLER' | 'DEALER' | 'RENTAL_PARTNER' | 'ADMIN'
export type ApprovalStatus = 'NONE' | 'PENDING' | 'VERIFIED' | 'REJECTED'

export interface User {
  id: string
  email: string
  phone: string
  fullName: string
  photoUrl: string | null
  city: string | null
  businessName: string | null
  gstin: string | null
  roles: Role[]
  emailVerified: boolean
  phoneVerified: boolean
  dealerStatus: ApprovalStatus
  partnerStatus: ApprovalStatus
  status: 'ACTIVE' | 'DEACTIVATED' | 'SUSPENDED'
  createdAt: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: User
}

export interface FieldIssue {
  field: string
  message: string
}

export interface ApiEnvelope<T> {
  success: true
  data: T
  meta?: { page: number; size: number; totalElements: number; totalPages: number }
}

export interface ApiErrorEnvelope {
  success: false
  error: { code: string; message: string; details?: FieldIssue[]; traceId?: string }
}

export interface PresignedUpload {
  url: string
  key: string
  contentType: string
  contentLength: number
  expiresInSeconds: number
}
