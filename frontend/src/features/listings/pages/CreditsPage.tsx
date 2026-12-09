import { useQuery } from '@tanstack/react-query'
import { Alert } from '@/components/ui/Alert'
import { PageSpinner } from '@/components/ui/Spinner'
import { errorMessage } from '@/services/errors'
import { listingsApi } from '../api'

export default function CreditsPage() {
  const q = useQuery({ queryKey: ['credits'], queryFn: listingsApi.credits, staleTime: 10 * 60_000 })
  return (
    <div className="mx-auto max-w-4xl px-4 py-12">
      <h1 className="text-3xl font-extrabold tracking-tight">Photo credits</h1>
      <p className="mt-3 text-slate-600">
        Demo vehicle photographs come from Wikimedia Commons and are used under their Creative Commons or public-domain licences. They show the model
        in general and are not photographs of the listed cars. Thank you to the photographers.
      </p>
      {q.isPending && <PageSpinner />}
      {q.isError && <div className="mt-6"><Alert kind="error">{errorMessage(q.error)}</Alert></div>}
      {q.data && (
        <ul className="mt-8 divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white">
          {q.data.map((c, i) => (
            <li key={i} className="flex flex-wrap items-baseline justify-between gap-2 px-5 py-3 text-sm">
              <span className="font-medium">{c.author ?? 'Unknown author'}<span className="ml-2 text-xs font-normal text-slate-500">{c.subject}</span></span>
              <span className="flex gap-3 text-slate-600">
                {c.license && (c.licenseUrl ? <a href={c.licenseUrl} target="_blank" rel="noopener noreferrer" className="underline">{c.license}</a> : <span>{c.license}</span>)}
                {c.sourceUrl && <a href={c.sourceUrl} target="_blank" rel="noopener noreferrer" className="text-accent underline">Source</a>}
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
