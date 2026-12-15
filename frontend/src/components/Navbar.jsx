import { useEffect, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { ArrowRight, LogIn, Menu, X } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import Logo from './Logo'
import ThemeSwitcher, { ThemeOptions } from './ThemeSwitcher'
import { useScrollSpy } from '../hooks/useScrollSpy'
import { useScrollTo } from '../hooks/useScrollTo'
import { NAV_LINKS } from './navLinks'

const NAV_IDS = NAV_LINKS.map((l) => l.id)

export default function Navbar() {
  const active = useScrollSpy(NAV_IDS)
  const scrollTo = useScrollTo()
  const [scrolled, setScrolled] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const { user } = useAuth()

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 12)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  // Lock page scroll and allow Escape while the mobile menu is open.
  useEffect(() => {
    if (!menuOpen) return
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKey = (e) => e.key === 'Escape' && setMenuOpen(false)
    const onResize = () => window.innerWidth >= 1024 && setMenuOpen(false)
    window.addEventListener('keydown', onKey)
    window.addEventListener('resize', onResize)
    return () => {
      document.body.style.overflow = prev
      window.removeEventListener('keydown', onKey)
      window.removeEventListener('resize', onResize)
    }
  }, [menuOpen])

  const go = (id) => {
    setMenuOpen(false)
    // Let the menu close (and scroll unlock) before scrolling.
    requestAnimationFrame(() => scrollTo(id))
  }

  return (
    <header className="fixed inset-x-0 top-0 z-40 px-3 pt-3 sm:px-5">
      <motion.nav
        aria-label="Main"
        initial={{ y: -24, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        transition={{ duration: 0.6, ease: [0.22, 1, 0.36, 1] }}
        className={`mx-auto flex max-w-7xl items-center justify-between gap-4 rounded-3xl px-3 py-2.5 transition-all duration-300 sm:px-4 ${
          scrolled || menuOpen ? 'glass-strong' : 'border border-transparent'
        }`}
      >
        <a
          href="#home"
          onClick={(e) => {
            e.preventDefault()
            go('home')
          }}
          className="rounded-2xl px-1"
          aria-label="AUTOINTEL home"
        >
          <Logo />
        </a>

        <ul className="hidden items-center gap-1 rounded-2xl p-1 lg:flex">
          {NAV_LINKS.map((link) => {
            const isActive = active === link.id
            return (
              <li key={link.id}>
                <a
                  href={`#${link.id}`}
                  onClick={(e) => {
                    e.preventDefault()
                    go(link.id)
                  }}
                  aria-current={isActive ? 'true' : undefined}
                  className={`relative block rounded-xl px-4 py-2 text-sm font-semibold transition-colors ${
                    isActive ? 'text-ink' : 'text-muted hover:text-ink'
                  }`}
                >
                  {isActive && (
                    <motion.span
                      layoutId="nav-indicator"
                      className="absolute inset-0 rounded-xl bg-surface-strong shadow-sm ring-1 ring-line"
                      transition={{ type: 'spring', stiffness: 380, damping: 32 }}
                    />
                  )}
                  <span className="relative">{link.label}</span>
                  {isActive && (
                    <motion.span layoutId="nav-dot" className="absolute -bottom-0.5 left-1/2 h-1 w-5 -translate-x-1/2 rounded-full bg-brand" />
                  )}
                </a>
              </li>
            )
          })}
        </ul>

        <div className="flex items-center gap-2">
          <div className="hidden lg:block">
            <ThemeSwitcher />
          </div>
          <Link
            to={user ? '/app' : '/login'}
            className="btn-shine bg-brand hidden items-center gap-1.5 rounded-2xl px-4 py-2.5 text-sm font-bold text-white sm:inline-flex"
          >
            {user ? 'Open dashboard' : 'Sign in'} {user ? <ArrowRight size={16} aria-hidden="true" /> : <LogIn size={16} aria-hidden="true" />}
          </Link>
          <motion.button
            type="button"
            whileTap={{ scale: 0.92 }}
            onClick={() => setMenuOpen((o) => !o)}
            aria-expanded={menuOpen}
            aria-controls="mobile-menu"
            aria-label={menuOpen ? 'Close menu' : 'Open menu'}
            className="glass grid h-11 w-11 place-items-center rounded-2xl text-ink lg:hidden"
          >
            <AnimatePresence mode="wait" initial={false}>
              <motion.span
                key={menuOpen ? 'x' : 'menu'}
                initial={{ rotate: -90, opacity: 0 }}
                animate={{ rotate: 0, opacity: 1 }}
                exit={{ rotate: 90, opacity: 0 }}
                transition={{ duration: 0.18 }}
              >
                {menuOpen ? <X size={20} /> : <Menu size={20} />}
              </motion.span>
            </AnimatePresence>
          </motion.button>
        </div>
      </motion.nav>

      <AnimatePresence>
        {menuOpen && (
          <>
            <motion.div
              key="backdrop"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setMenuOpen(false)}
              className="fixed inset-0 -z-10 bg-navy/30 backdrop-blur-sm lg:hidden"
              aria-hidden="true"
            />
            <motion.div
              key="menu"
              id="mobile-menu"
              initial={{ opacity: 0, y: -16, scale: 0.98 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: -16, scale: 0.98 }}
              transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
              className="glass-strong mx-auto mt-2 max-h-[calc(100dvh-96px)] max-w-7xl overflow-y-auto rounded-3xl p-4 lg:hidden"
            >
              <motion.ul initial="hidden" animate="show" variants={{ show: { transition: { staggerChildren: 0.05 } } }} className="flex flex-col gap-1">
                {NAV_LINKS.map((link) => (
                  <motion.li key={link.id} variants={{ hidden: { opacity: 0, x: -12 }, show: { opacity: 1, x: 0 } }}>
                    <a
                      href={`#${link.id}`}
                      onClick={(e) => {
                        e.preventDefault()
                        go(link.id)
                      }}
                      aria-current={active === link.id ? 'true' : undefined}
                      className={`flex items-center justify-between rounded-2xl px-4 py-3 text-base font-semibold ${
                        active === link.id ? 'bg-surface text-ink ring-1 ring-line' : 'text-muted'
                      }`}
                    >
                      {link.label}
                      <ArrowRight size={16} className="opacity-50" aria-hidden="true" />
                    </a>
                  </motion.li>
                ))}
              </motion.ul>
              <div className="my-4 h-px bg-line" />
              <ThemeOptions />
              <Link
                to={user ? '/app' : '/login'}
                className="btn-shine bg-brand mt-4 flex w-full items-center justify-center gap-2 rounded-2xl px-4 py-3.5 text-sm font-bold text-white sm:hidden"
              >
                {user ? 'Open dashboard' : 'Sign in'} <ArrowRight size={16} aria-hidden="true" />
              </Link>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </header>
  )
}
