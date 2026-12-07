import { motion } from 'framer-motion'
import { ArrowRight, CarFront, KeyRound, Tag } from 'lucide-react'
import { Link } from 'react-router-dom'

const EXPERIENCES = [
  { to: '/buy', title: 'Buy', Icon: CarFront, text: 'Browse pre-owned cars with transparent, labelled vehicle information.', milestone: 'Milestone 2' },
  { to: '/sell', title: 'Sell', Icon: Tag, text: 'List your car through a guided flow and manage enquiries in one place.', milestone: 'Milestone 3' },
  { to: '/rent', title: 'Rent', Icon: KeyRound, text: 'Book self-drive cars by the hour or day with clear pricing.', milestone: 'Milestone 4' },
]

export default function HomePage() {
  return (
    <>
      <section className="bg-navy-900 text-white">
        <div className="mx-auto max-w-7xl px-4 py-20 md:py-28">
          <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.4 }} className="max-w-2xl">
            <p className="text-sm font-semibold uppercase tracking-widest text-blue-300">Buy · Sell · Rent</p>
            <h1 className="mt-4 text-4xl font-extrabold leading-tight tracking-tight md:text-6xl">One account for everything on four wheels.</h1>
            <p className="mt-5 text-lg text-slate-300">
              AutoHive is a trusted marketplace for pre-owned cars and self-drive rentals across India. We label what is verified, what is seller-provided,
              and what we do not know.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Link to="/register" className="inline-flex items-center gap-2 rounded-xl bg-accent px-6 py-3 font-semibold hover:bg-accent-600">
                Create account <ArrowRight className="h-4 w-4" aria-hidden />
              </Link>
              <Link to="/login" className="inline-flex items-center rounded-xl border border-white/30 px-6 py-3 font-semibold hover:bg-white/10">Sign in</Link>
            </div>
          </motion.div>
        </div>
      </section>
      <section className="mx-auto max-w-7xl px-4 py-14">
        <h2 className="text-2xl font-bold tracking-tight">Three ways to use AutoHive</h2>
        <ul className="mt-6 grid gap-5 md:grid-cols-3">
          {EXPERIENCES.map(({ to, title, Icon, text, milestone }) => (
            <li key={to}>
              <Link to={to} className="block h-full rounded-2xl border border-slate-200 bg-white p-6 shadow-card transition hover:-translate-y-0.5 hover:border-accent">
                <Icon className="h-7 w-7 text-accent" aria-hidden />
                <h3 className="mt-4 text-xl font-bold">{title}</h3>
                <p className="mt-2 text-slate-600">{text}</p>
                <p className="mt-4 text-xs font-semibold uppercase tracking-wide text-slate-500">Launching in {milestone}</p>
              </Link>
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}
