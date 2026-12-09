import { useQuery } from '@tanstack/react-query'
import { Heart, TrendingDown } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { CardSkeleton } from '@/components/ui/Skeleton'
import { VehicleCard } from '@/components/domain/VehicleCard'
import { ListingCardActions } from '@/features/listings/components/ListingCardActions'
import { errorMessage } from '@/services/errors'
import { formatPrice } from '@/utils/format'
import { engagementApi } from '../api'

export default function WishlistPage() {
  const q = useQuery({ queryKey: ['favourites'], queryFn: engagementApi.favourites })
  return (
    <div>
      <h1 className="text-3xl font-extrabold tracking-tight">Wishlist</h1>
      <p className="mt-1 text-slate-600">Cars you saved. We flag them here when the price drops.</p>
      <div className="mt-8">
        {q.isPending && <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">{Array.from({ length: 3 }, (_, i) => <CardSkeleton key={i} />)}</div>}
        {q.isError && <Alert kind="error">{errorMessage(q.error)}</Alert>}
        {q.data && q.data.length === 0 && (
          <EmptyState icon={Heart} title="No saved cars yet" action={<Link to="/buy"><Button>Browse cars</Button></Link>}>Tap the heart on any car to save it here.</EmptyState>
        )}
        {q.data && q.data.length > 0 && (
          <ul className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
            {q.data.map((f) => (
              <li key={f.listing.id}>
                {f.priceDropped && (
                  <p className="mb-2 flex items-center gap-1.5 rounded-xl bg-emerald-50 px-3 py-2 text-sm font-semibold text-emerald-800">
                    <TrendingDown className="h-4 w-4" aria-hidden /> Price dropped from {formatPrice(f.priceAtSave)}
                  </p>
                )}
                <VehicleCard listing={f.listing} actions={<ListingCardActions listing={f.listing} />} />
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
