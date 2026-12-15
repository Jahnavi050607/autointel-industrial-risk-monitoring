import { useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, Monitor, Moon, Palette, Pause, Sparkles, Sun } from 'lucide-react'
import { useTheme } from '../context/ThemeContext'
import { THEMES } from '../context/themes'

const MODE_OPTIONS = [
  { id: 'light', label: 'Light', icon: Sun },
  { id: 'dark', label: 'Dark', icon: Moon },
  { id: 'system', label: 'System', icon: Monitor },
]
const MOTION_OPTIONS = [
  { id: 'full', label: 'Full motion', icon: Sparkles },
  { id: 'reduced', label: 'Reduced', icon: Pause },
]

function Segmented({ name, options, value, onChange }) {
  return (
    <div role="radiogroup" aria-label={name} className="grid gap-1 rounded-2xl border border-line bg-bg/40 p-1" style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}>
      {options.map(({ id, label, icon: Icon }) => {
        const active = value === id
        return (
          <button
            key={id}
            type="button"
            role="radio"
            aria-checked={active}
            onClick={() => onChange(id)}
            className={`relative flex items-center justify-center gap-1.5 rounded-xl px-2 py-2 text-xs font-semibold transition-colors ${active ? 'text-ink' : 'text-soft hover:text-ink'}`}
          >
            {active && (
              <motion.span layoutId={`seg-${name}`} className="absolute inset-0 rounded-xl bg-surface-strong shadow-sm ring-1 ring-line" transition={{ type: 'spring', stiffness: 420, damping: 34 }} />
            )}
            <Icon size={14} className="relative" aria-hidden="true" />
            <span className="relative">{label}</span>
          </button>
        )
      })}
    </div>
  )
}

/** The panel content; used inside the desktop popover and inline in the mobile menu. */
export function ThemeOptions() {
  const { theme, mode, motion: motionPref, setTheme, setMode, setMotion, osReducedMotion } = useTheme()
  return (
    <div className="flex flex-col gap-5">
      <div>
        <p className="mb-2 text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Theme</p>
        <div role="radiogroup" aria-label="Colour theme" className="flex flex-col gap-1">
          {THEMES.map((t) => {
            const active = theme === t.id
            return (
              <button
                key={t.id}
                type="button"
                role="radio"
                aria-checked={active}
                onClick={() => setTheme(t.id)}
                className={`flex items-center gap-3 rounded-2xl px-3 py-2.5 text-left transition-colors ${active ? 'bg-surface-strong ring-1 ring-line' : 'hover:bg-surface'}`}
              >
                <span
                  className="h-8 w-8 shrink-0 rounded-xl shadow-inner"
                  style={{ background: `linear-gradient(135deg, ${t.swatch.join(', ')})` }}
                  aria-hidden="true"
                />
                <span className="min-w-0 flex-1">
                  <span className="block text-sm font-bold text-ink">{t.name}</span>
                  <span className="block text-xs text-soft">{t.description}</span>
                </span>
                {active && <Check size={16} className="text-[var(--label)]" aria-hidden="true" />}
              </button>
            )
          })}
        </div>
      </div>
      <div>
        <p className="mb-2 text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Appearance</p>
        <Segmented name="Appearance" options={MODE_OPTIONS} value={mode} onChange={setMode} />
      </div>
      <div>
        <p className="mb-2 text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Animations</p>
        <Segmented name="Animations" options={MOTION_OPTIONS} value={motionPref} onChange={setMotion} />
        {osReducedMotion && (
          <p className="mt-2 text-xs text-soft">Your device asks for reduced motion, so large animations stay off.</p>
        )}
      </div>
      <p className="text-xs text-soft">Saved on this device and applied across AUTOINTEL.</p>
    </div>
  )
}

export default function ThemeSwitcher() {
  const [open, setOpen] = useState(false)
  const wrapRef = useRef(null)
  const buttonRef = useRef(null)

  useEffect(() => {
    if (!open) return
    const onDown = (e) => {
      if (!wrapRef.current?.contains(e.target)) setOpen(false)
    }
    const onKey = (e) => {
      if (e.key === 'Escape') {
        setOpen(false)
        buttonRef.current?.focus()
      }
    }
    document.addEventListener('pointerdown', onDown)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  return (
    <div ref={wrapRef} className="relative">
      <motion.button
        ref={buttonRef}
        type="button"
        whileTap={{ scale: 0.94 }}
        onClick={() => setOpen((o) => !o)}
        aria-expanded={open}
        aria-haspopup="dialog"
        aria-label="Theme settings"
        className="glass grid h-11 w-11 place-items-center rounded-2xl text-ink"
      >
        <Palette size={19} aria-hidden="true" />
      </motion.button>
      <AnimatePresence>
        {open && (
          <motion.div
            role="dialog"
            aria-label="Theme settings"
            initial={{ opacity: 0, y: -8, scale: 0.97 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -8, scale: 0.97 }}
            transition={{ duration: 0.2 }}
            className="glass-strong absolute right-0 z-50 mt-3 w-[320px] origin-top-right rounded-3xl p-4"
          >
            <ThemeOptions />
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}
