import { ShareButton } from './ContactPanel'
import type { ListingDetail } from '@/types/listing'

/** Actions on the detail page. Enquiry, callback, test drive, favourite and compare are added in Milestone 3. */
export function ListingActions({ detail }: { detail: ListingDetail }) {
  return <ShareButton title={detail.summary.title} className="w-full" />
}
