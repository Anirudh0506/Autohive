import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router-dom'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'
import { engagementApi } from './api'

/** Favourite state and toggle for the signed-in user. Anonymous users are sent to sign in and brought back. */
export function useFavourites() {
  const authed = useAuthStore((s) => s.status === 'authenticated')
  const qc = useQueryClient()
  const navigate = useNavigate()
  const location = useLocation()

  const ids = useQuery({ queryKey: ['favourite-ids'], queryFn: engagementApi.favouriteIds, enabled: authed, staleTime: 60_000 })
  const set = new Set(ids.data ?? [])

  const toggle = useMutation({
    mutationFn: async ({ id, on }: { id: string; on: boolean }) => (on ? engagementApi.addFavourite(id) : engagementApi.removeFavourite(id)),
    onMutate: async ({ id, on }) => {
      await qc.cancelQueries({ queryKey: ['favourite-ids'] })
      const prev = qc.getQueryData<string[]>(['favourite-ids']) ?? []
      qc.setQueryData<string[]>(['favourite-ids'], on ? [...new Set([...prev, id])] : prev.filter((x) => x !== id))
      return { prev }
    },
    onError: (err, _v, ctx) => {
      if (ctx) qc.setQueryData(['favourite-ids'], ctx.prev)
      toast.error(errorMessage(err))
    },
    onSuccess: (_d, { on }) => toast.success(on ? 'Saved to your wishlist' : 'Removed from your wishlist'),
    onSettled: () => {
      void qc.invalidateQueries({ queryKey: ['favourite-ids'] })
      void qc.invalidateQueries({ queryKey: ['favourites'] })
    },
  })

  return {
    isFavourite: (id: string) => set.has(id),
    toggle: (id: string) => {
      if (!authed) {
        navigate('/login', { state: { from: location.pathname + location.search } })
        return
      }
      toggle.mutate({ id, on: !set.has(id) })
    },
  }
}
