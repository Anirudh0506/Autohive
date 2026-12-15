import { get, post } from '@/services/apiClient'
export interface AppNotification { id: string; type: string; title: string; body: string; link: string | null; read: boolean; createdAt: string }
export interface Inbox { items: AppNotification[]; unread: number }
export const notificationsApi = {
  unread: () => get<{ unread: number }>('/notifications/unread-count'),
  inbox: () => get<Inbox>('/notifications?size=15'),
  read: (id: string) => post(`/notifications/${id}/read`),
  readAll: () => post('/notifications/read-all'),
}
