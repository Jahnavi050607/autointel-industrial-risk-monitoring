import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'

import { MODES, MOTIONS, THEMES } from './themes'

const STORAGE_KEY = 'autointel:preferences'

const media = (query) => (typeof window !== 'undefined' && window.matchMedia ? window.matchMedia(query) : null)

function loadPreferences() {
  const osReduced = media('(prefers-reduced-motion: reduce)')?.matches ?? false
  const defaults = { theme: 'frosted', mode: 'system', motion: osReduced ? 'reduced' : 'full' }
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
    return {
      theme: THEMES.some((t) => t.id === saved.theme) ? saved.theme : defaults.theme,
      mode: MODES.includes(saved.mode) ? saved.mode : defaults.mode,
      motion: MOTIONS.includes(saved.motion) ? saved.motion : defaults.motion,
    }
  } catch {
    return defaults
  }
}

const ThemeContext = createContext(null)

export function ThemeProvider({ children }) {
  const [prefs, setPrefs] = useState(loadPreferences)
  const [systemDark, setSystemDark] = useState(() => media('(prefers-color-scheme: dark)')?.matches ?? false)
  const [osReducedMotion, setOsReducedMotion] = useState(
    () => media('(prefers-reduced-motion: reduce)')?.matches ?? false,
  )

  // Follow OS changes live (used by "System" mode and to respect reduced motion).
  useEffect(() => {
    const dark = media('(prefers-color-scheme: dark)')
    const motion = media('(prefers-reduced-motion: reduce)')
    const onDark = (e) => setSystemDark(e.matches)
    const onMotion = (e) => setOsReducedMotion(e.matches)
    dark?.addEventListener('change', onDark)
    motion?.addEventListener('change', onMotion)
    return () => {
      dark?.removeEventListener('change', onDark)
      motion?.removeEventListener('change', onMotion)
    }
  }, [])

  const resolvedMode = prefs.mode === 'system' ? (systemDark ? 'dark' : 'light') : prefs.mode
  const reducedMotion = prefs.motion === 'reduced' || osReducedMotion

  // Apply to <html> so every page and component picks up the same CSS variables.
  useEffect(() => {
    const root = document.documentElement
    root.dataset.theme = prefs.theme
    root.dataset.mode = resolvedMode
    root.dataset.motion = reducedMotion ? 'reduced' : 'full'
    root.style.colorScheme = resolvedMode
    const bg = getComputedStyle(root).getPropertyValue('--bg').trim()
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', bg || '#F5F9FC')
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(prefs))
    } catch {
      /* storage unavailable (private mode): preferences still apply for this visit */
    }
  }, [prefs, resolvedMode, reducedMotion])

  const update = useCallback((patch) => setPrefs((p) => ({ ...p, ...patch })), [])

  const value = useMemo(
    () => ({
      ...prefs,
      resolvedMode,
      reducedMotion,
      osReducedMotion,
      setTheme: (theme) => update({ theme }),
      setMode: (mode) => update({ mode }),
      setMotion: (motion) => update({ motion }),
    }),
    [prefs, resolvedMode, reducedMotion, osReducedMotion, update],
  )

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useTheme() {
  const ctx = useContext(ThemeContext)
  if (!ctx) throw new Error('useTheme must be used inside <ThemeProvider>')
  return ctx
}
