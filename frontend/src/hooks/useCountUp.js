import { useEffect, useRef, useState } from 'react'
import { animate, useInView } from 'framer-motion'
import { useTheme } from '../context/ThemeContext'

/** Counts from 0 to `target` once the element scrolls into view. */
export function useCountUp(target, duration = 1.6) {
  const ref = useRef(null)
  const isInView = useInView(ref, { once: true, amount: 0.6 })
  const { reducedMotion } = useTheme()
  const [value, setValue] = useState(0)

  useEffect(() => {
    if (!isInView || reducedMotion) return
    const controls = animate(0, target, {
      duration,
      ease: [0.22, 1, 0.36, 1],
      onUpdate: (v) => setValue(Math.round(v)),
    })
    return () => controls.stop()
  }, [isInView, target, duration, reducedMotion])

  return [ref, reducedMotion && isInView ? target : value]
}
