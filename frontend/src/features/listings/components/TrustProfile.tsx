import { ShieldCheck } from 'lucide-react'
import { TrustChip } from '@/components/domain/TrustChip'
import type { ListingDetail } from '@/types/listing'

export function TrustProfile({ detail }: { detail: ListingDetail }) {
  const verified = detail.trust.filter((t) => t.provenance === 'VERIFIED').length
  return (
    <section aria-labelledby="trust-h" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
      <div className="flex items-start gap-3">
        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-navy-900 text-white"><ShieldCheck className="h-5 w-5" aria-hidden /></span>
        <div>
          <h2 id="trust-h" className="text-xl font-bold">Vehicle Trust Profile</h2>
          <p className="mt-1 text-sm text-slate-600">
            {verified > 0 ? `${verified} of ${detail.trust.length} items verified by AutoHive.` : 'Nothing on this vehicle has been verified by AutoHive yet.'} Every item shows where the information came from.
          </p>
        </div>
      </div>
      <ul className="mt-5 divide-y divide-slate-100">
        {detail.trust.map((t) => (
          <li key={t.key} className="flex flex-wrap items-start justify-between gap-x-4 gap-y-2 py-3.5">
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-navy-900">{t.label}</p>
              <p className={`mt-0.5 text-sm ${t.value ? 'text-slate-600' : 'text-slate-400'}`}>{t.value ?? 'No information has been provided or verified.'}</p>
            </div>
            <TrustChip provenance={t.provenance} />
          </li>
        ))}
      </ul>
      <dl className="mt-5 grid gap-2 rounded-xl bg-slate-50 p-4 text-xs text-slate-600 sm:grid-cols-3">
        <div><dt className="font-semibold text-emerald-700">Verified</dt><dd>Checked against a document or inspection by AutoHive.</dd></div>
        <div><dt className="font-semibold text-amber-800">Seller-provided</dt><dd>Stated by the seller. Not independently checked.</dd></div>
        <div><dt className="font-semibold text-slate-700">Not available</dt><dd>No information. We never assume a clean history.</dd></div>
      </dl>
      <p className="mt-3 text-xs text-slate-500">Inspection score: {detail.inspectionScore === null ? 'no inspection has been carried out on this vehicle.' : `${detail.inspectionScore}/100`}</p>
    </section>
  )
}
