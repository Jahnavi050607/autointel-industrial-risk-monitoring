import { motion } from 'framer-motion'
import { ArrowLeft } from 'lucide-react'
import { Link, NavLink } from 'react-router-dom'
import Logo from './Logo'
import { APP_NAV } from './app/navItems'
import { useAuth } from '../context/AuthContext'

export default function Sidebar({ onNavigate }) {
  const { can } = useAuth()
  return (
    <nav aria-label="Application" className="flex h-full flex-col gap-6">
      <Link to="/" className="px-2" onClick={onNavigate} aria-label="AUTOINTEL home">
        <Logo size={34} />
      </Link>
      <ul className="flex flex-col gap-1">
        {APP_NAV.filter((i) => !i.role || can(i.role)).map(({ to, label, icon: Icon, end }) => (
          <li key={to}>
            <NavLink to={to} end={end} onClick={onNavigate} className="relative block rounded-2xl">
              {({ isActive }) => (
                <span className={`relative flex items-center gap-3 rounded-2xl px-3.5 py-2.5 text-sm font-semibold transition-colors ${isActive ? 'text-ink' : 'text-muted hover:text-ink'}`}>
                  {isActive && (
                    <motion.span layoutId="sidebar-indicator" className="absolute inset-0 rounded-2xl bg-surface-strong shadow-sm ring-1 ring-line" transition={{ type: 'spring', stiffness: 380, damping: 32 }} />
                  )}
                  {isActive && <motion.span layoutId="sidebar-bar" className="bg-brand absolute top-2 bottom-2 left-0 w-1 rounded-full" />}
                  <Icon size={18} className="relative" aria-hidden="true" />
                  <span className="relative">{label}</span>
                </span>
              )}
            </NavLink>
          </li>
        ))}
      </ul>
      <div className="mt-auto">
        <Link to="/" onClick={onNavigate} className="flex items-center gap-2 rounded-2xl px-3.5 py-2.5 text-sm font-semibold text-muted hover:text-ink">
          <ArrowLeft size={16} aria-hidden="true" /> About AUTOINTEL
        </Link>
      </div>
    </nav>
  )
}
