import { CalendarCheck, Heart, LayoutDashboard, MessageSquare, ShieldCheck, Store, UserCircle, Warehouse } from 'lucide-react'
import { NavLink, Outlet } from 'react-router-dom'
import { useAuthStore } from '@/store/authStore'

/** Sidebar shell for signed-in pages. Items appear only for roles the user holds (the backend enforces the same rules). */
export default function AccountLayout() {
  const user = useAuthStore((s) => s.user)
  const has = (r: string) => !!user?.roles.includes(r as never)
  const items = [
    { to: '/account', label: 'Profile', Icon: UserCircle, end: true, show: true },
    { to: '/account/wishlist', label: 'Wishlist', Icon: Heart, show: true },
    { to: '/account/enquiries', label: 'My enquiries', Icon: MessageSquare, show: true },
    { to: '/account/bookings', label: 'My bookings', Icon: CalendarCheck, show: true },
    { to: '/seller', label: 'Seller dashboard', Icon: Store, show: has('SELLER') || has('DEALER') },
    { to: '/partner', label: 'Rental partner', Icon: Warehouse, show: has('RENTAL_PARTNER') },
    { to: '/admin', label: 'Admin: overview', Icon: LayoutDashboard, end: true, show: has('ADMIN') },
    { to: '/admin/listings', label: 'Admin: listings', Icon: ShieldCheck, show: has('ADMIN') },
    { to: '/admin/rentals', label: 'Admin: rentals', Icon: LayoutDashboard, show: has('ADMIN') },
  ].filter((i) => i.show)

  return (
    <div className="mx-auto grid max-w-7xl gap-8 px-4 py-10 lg:grid-cols-[15rem_1fr]">
      <nav aria-label="Account" className="lg:sticky lg:top-24 lg:self-start">
        <ul className="flex gap-1 overflow-x-auto pb-2 lg:flex-col lg:overflow-visible lg:pb-0">
          {items.map(({ to, label, Icon, end }) => (
            <li key={to} className="shrink-0">
              <NavLink to={to} end={end} className={({ isActive }) => `flex items-center gap-2.5 whitespace-nowrap rounded-xl px-3.5 py-2.5 text-sm font-semibold transition-colors ${isActive ? 'bg-navy-900 text-white' : 'text-navy-800 hover:bg-slate-100'}`}>
                <Icon className="h-4 w-4" aria-hidden />{label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <div className="min-w-0"><Outlet /></div>
    </div>
  )
}
