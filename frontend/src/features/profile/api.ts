import axios from 'axios'
import { get, patch, post } from '@/services/apiClient'
import type { PresignedUpload, User } from '@/types/api'

export const MAX_PHOTO_BYTES = 5 * 1024 * 1024
export const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp']

export const profileApi = {
  me: () => get<User>('/users/me'),
  update: (body: { fullName: string; city?: string; dateOfBirth?: string }) => patch<User>('/users/me', body),
  becomeSeller: () => post<User>('/users/me/roles/seller'),
  applyDealer: (body: { businessName: string; gstin?: string }) => post<User>('/users/me/roles/dealer', body),
  applyPartner: (body: { businessName: string; gstin?: string }) => post<User>('/users/me/roles/rental-partner', body),
  changePassword: (body: { currentPassword: string; newPassword: string }) => post('/users/me/password', body),
  deactivate: (password: string) => post('/users/me/deactivate', { password }),

  /** Presign, upload straight to object storage, then ask the backend to validate and attach the file. */
  async uploadPhoto(file: File): Promise<User> {
    const upload = await post<PresignedUpload>('/users/me/photo/upload-url', { contentType: file.type, sizeBytes: file.size })
    // Plain axios on purpose: the storage endpoint must not receive our Authorization header or cookies.
    await axios.put(upload.url, file, { headers: { 'Content-Type': upload.contentType }, withCredentials: false })
    return post<User>('/users/me/photo/confirm', { key: upload.key })
  },
}
