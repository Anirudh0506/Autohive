import { post } from '@/services/apiClient'
import type { AuthResponse } from '@/types/api'

export const authApi = {
  register: (body: { email: string; phone: string; password: string; fullName: string }) =>
    post<AuthResponse>('/auth/register', body),
  login: (body: { identifier: string; password: string }) => post<AuthResponse>('/auth/login', body),
  requestLoginOtp: (phone: string) => post('/auth/otp/login/request', { phone }),
  verifyLoginOtp: (phone: string, otp: string) => post<AuthResponse>('/auth/otp/login/verify', { phone, otp }),
  requestPhoneOtp: () => post('/auth/phone/otp/request'),
  verifyPhoneOtp: (otp: string) => post('/auth/phone/otp/verify', { otp }),
  logout: () => post('/auth/logout'),
  verifyEmail: (token: string) => post('/auth/verify-email', { token }),
  resendVerification: () => post('/auth/resend-verification'),
  forgotPassword: (email: string) => post('/auth/forgot-password', { email }),
  resetPassword: (token: string, newPassword: string) => post('/auth/reset-password', { token, newPassword }),
}
