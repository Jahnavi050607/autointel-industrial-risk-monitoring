import { useCallback } from 'react'
import { useTheme } from '../context/ThemeContext'

/** Smoothly scrolls to a section id and keeps the URL hash in sync (#features etc.). */
export function useScrollTo() {
  const { reducedMotion } = useTheme()
  return useCallback(
    (id) => {
      const behavior = reducedMotion ? 'auto' : 'smooth'
      if (id === 'home') {
        window.scrollTo({ top: 0, behavior })
      } else {
        document.getElementById(id)?.scrollIntoView({ behavior, block: 'start' })
      }
      window.history.replaceState(null, '', id === 'home' ? window.location.pathname : `#${id}`)
    },
    [reducedMotion],
  )
}
