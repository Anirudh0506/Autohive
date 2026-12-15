import { useQuery } from '@tanstack/react-query'
import { MessageSquareText } from 'lucide-react'
import { Stars } from '@/components/ui/Stars'
import { reviewsApi } from './api'
export function ReviewsSection({ rentalId }: { rentalId: string }) {
  const q = useQuery({ queryKey: ['reviews', rentalId], queryFn: () => reviewsApi.forRental(rentalId) })
  if (q.isPending || q.isError) return null
  const d = q.data
  return (
    <section aria-labelledby="reviews-h">
      <h2 id="reviews-h" className="flex items-center gap-2 text-xl font-bold"><MessageSquareText className="h-5 w-5 text-accent" aria-hidden />Reviews</h2>
      {d.count === 0 ? (
        <p className="mt-2 text-sm text-slate-600">No reviews yet. Only renters who finished a trip can leave one.</p>
      ) : (
        <>
          <p className="mt-2 flex items-center gap-2 text-sm"><Stars value={d.average ?? 0} /><strong>{(d.average ?? 0).toFixed(1)}</strong><span className="text-slate-500">from {d.count} {d.count === 1 ? 'review' : 'reviews'}</span></p>
          <ul className="mt-4 space-y-3">
            {d.items.map((r) => (
              <li key={r.id} className="rounded-xl border border-slate-200 bg-white p-4">
                <div className="flex items-center justify-between gap-3"><p className="font-semibold">{r.reviewer}</p><Stars value={r.rating} className="h-3.5 w-3.5" /></div>
                {r.comment && <p className="mt-1.5 text-sm text-slate-700">{r.comment}</p>}
                <p className="mt-2 text-xs text-slate-500">{new Date(r.createdAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</p>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}
