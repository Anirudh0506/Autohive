import { GitCompareArrows, Heart } from 'lucide-react'
import { useFavourites } from '@/features/engagement/useFavourites'
import { MAX_COMPARE, useCompareStore } from '@/store/compareStore'
import { toast } from '@/store/toastStore'
import type { ListingSummary } from '@/types/listing'

const btn = 'flex h-9 w-9 items-center justify-center rounded-full bg-white/95 shadow backdrop-blur transition hover:scale-110 hover:bg-white'

/** Favourite and compare controls shown on a card's photo. */
export function ListingCardActions({ listing }: { listing: ListingSummary }) {
  const { isFavourite, toggle } = useFavourites()
  const compare = useCompareStore()
  const fav = isFavourite(listing.id)
  const inCompare = compare.items.some((i) => i.id === listing.id)

  const onCompare = () => {
    if (inCompare) return compare.remove(listing.id)
    const ok = compare.add({ id: listing.id, title: `${listing.brand} ${listing.model}`, thumbUrl: listing.cover?.thumbUrl ?? null })
    if (!ok) toast.info(`You can compare up to ${MAX_COMPARE} cars. Remove one first.`)
  }

  return (
    <>
      <button type="button" onClick={onCompare} aria-pressed={inCompare} aria-label={inCompare ? `Remove ${listing.title} from compare` : `Add ${listing.title} to compare`} className={`${btn} ${inCompare ? 'text-accent' : 'text-slate-600'}`}>
        <GitCompareArrows className="h-[18px] w-[18px]" />
      </button>
      <button type="button" onClick={() => toggle(listing.id)} aria-pressed={fav} aria-label={fav ? `Remove ${listing.title} from wishlist` : `Save ${listing.title} to wishlist`} className={btn}>
        <Heart className={`h-[18px] w-[18px] ${fav ? 'fill-red-500 text-red-500' : 'text-slate-600'}`} />
      </button>
    </>
  )
}
