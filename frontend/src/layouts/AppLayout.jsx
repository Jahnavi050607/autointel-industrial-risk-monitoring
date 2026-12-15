import { useEffect, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { LogOut, Menu, X } from 'lucide-react'
import { Outlet, useLocation } from 'react-router-dom'
import Sidebar from '../components/Sidebar'
import ThemeSwitcher from '../components/ThemeSwitcher'
import FactoryBackground from '../components/FactoryBackground'
import { useAuth } from '../context/AuthContext'
import { pageTransition } from '../animations/variants'
import ErrorBoundary from '../components/ErrorBoundary'

export default function AppLayout() {
  const { user, logout } = useAuth()
  const location = useLocation()
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (!open) return
    const onKey = (e) => e.key === 'Escape' && setOpen(false)
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open])

  useEffect(() => {
    window.scrollTo(0, 0)
  }, [location.pathname])

  return (
    <div className="relative min-h-screen">
      <FactoryBackground />
      <aside className="glass fixed inset-y-3 left-3 z-30 hidden w-64 rounded-3xl p-4 lg:block">
        <Sidebar />
      </aside>

      <AnimatePresence>
        {open && (
          <>
            <motion.div key="bd" className="fixed inset-0 z-40 bg-navy/40 backdrop-blur-sm lg:hidden" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={() => setOpen(false)} />
            <motion.aside
              key="drawer"
              className="glass-strong fixed inset-y-3 left-3 z-50 w-72 rounded-3xl p-4 lg:hidden"
              initial={{ x: -320 }}
              animate={{ x: 0 }}
              exit={{ x: -320 }}
              transition={{ type: 'spring', stiffness: 320, damping: 34 }}
            >
              <button type="button" onClick={() => setOpen(false)} className="absolute top-4 right-4 rounded-xl p-1.5 text-soft hover:text-ink" aria-label="Close menu">
                <X size={18} />
              </button>
              <Sidebar onNavigate={() => setOpen(false)} />
            </motion.aside>
          </>
        )}
      </AnimatePresence>

      <div className="lg:pl-[17.5rem]">
        <header className="sticky top-0 z-20 px-3 pt-3 sm:px-5">
          <div className="glass-strong flex items-center justify-between gap-3 rounded-3xl px-3 py-2.5">
            <button type="button" onClick={() => setOpen(true)} className="glass grid h-10 w-10 place-items-center rounded-2xl text-ink lg:hidden" aria-label="Open menu">
              <Menu size={19} />
            </button>
            <p className="hidden truncate pl-2 text-sm text-muted sm:block">
              Welcome, <span className="font-bold text-ink">{user?.full_name}</span>
            </p>
            <div className="ml-auto flex items-center gap-2">
              <span className="hidden rounded-full bg-[color-mix(in_srgb,var(--c1)_14%,transparent)] px-3 py-1 text-xs font-bold text-[var(--label)] capitalize sm:inline">{user?.role}</span>
              <ThemeSwitcher />
              <button type="button" onClick={logout} className="glass inline-flex h-11 items-center gap-2 rounded-2xl px-3 text-sm font-semibold text-ink" aria-label="Sign out">
                <LogOut size={17} aria-hidden="true" />
                <span className="hidden sm:inline">Sign out</span>
              </button>
            </div>
          </div>
        </header>
        <motion.main id="main" key={location.pathname} {...pageTransition} className="min-w-0 px-3 pt-6 pb-12 sm:px-5">
          <ErrorBoundary key={location.pathname}>
            <Outlet />
          </ErrorBoundary>
        </motion.main>
      </div>
    </div>
  )
}
