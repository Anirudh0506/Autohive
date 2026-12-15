import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Stars, StarInput } from '@/components/ui/Stars'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import { reviewsApi } from './api'
/** Shown on a completed booking: the renter's review if one exists, otherwise the form. */
export function ReviewForm({ bookingId, rentalId }: { bookingId: string; rentalId: string }) {
  const qc = useQueryClient()
  const mine = useQuery({ queryKey: ['review', bookingId], queryFn: () => reviewsApi.mine(bookingId) })
  const [rating, setRating] = useState(0)
  const [comment, setComment] = useState('')
  const [error, setError] = useState<string | null>(null)
  const submit = useMutation({
    mutationFn: () => reviewsApi.create(bookingId, { rating, comment: comment.trim() || undefined }),
    onSuccess: () => { toast.success('Thanks for your review'); void qc.invalidateQueries({ queryKey: ['review', bookingId] }); void qc.invalidateQueries({ queryKey: ['reviews', rentalId] }) },
    onError: (e) => setError(errorMessage(e)),
  })
  if (mine.isPending) return null
  if (mine.data) {
    return (
      <section className="mt-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-card" aria-labelledby="my-review-h">
        <h2 id="my-review-h" className="font-bold">Your review</h2>
        <div className="mt-2"><Stars value={mine.data.rating} /></div>
        {mine.data.comment && <p className="mt-2 text-sm text-slate-700">{mine.data.comment}</p>}
      </section>
    )
  }
  return (
    <section className="mt-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-card" aria-labelledby="review-h">
      <h2 id="review-h" className="font-bold">How was your trip?</h2>
      <p className="mt-1 text-sm text-slate-600">Your first name and last initial are shown with the review.</p>
      <div className="mt-3"><StarInput label="Your rating" value={rating} onChange={setRating} /></div>
      <label className="mt-4 block text-sm font-medium" htmlFor="review-comment">Comment (optional)</label>
      <textarea id="review-comment" rows={3} maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)} className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" />
      {error && <div className="mt-3"><Alert kind="error">{error}</Alert></div>}
      <Button className="mt-3" disabled={rating === 0} loading={submit.isPending} onClick={() => { setError(null); submit.mutate() }}>Submit review</Button>
    </section>
  )
}
