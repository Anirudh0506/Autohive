import { Link } from 'react-router-dom'

/** Honest placeholder for routes whose feature has not been built yet. It renders no fake data. */
export default function ComingSoonPage({ title, milestone, description }: { title: string; milestone: string; description: string }) {
  return (
    <div className="mx-auto max-w-xl px-4 py-24 text-center">
      <p className="text-sm font-semibold uppercase tracking-widest text-accent">{milestone}</p>
      <h1 className="mt-3 text-3xl font-bold tracking-tight">{title}</h1>
      <p className="mt-3 text-slate-600">{description}</p>
      <Link to="/" className="mt-8 inline-block font-semibold text-accent hover:underline">Back to home</Link>
    </div>
  )
}
