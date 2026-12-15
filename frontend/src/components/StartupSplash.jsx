import { useEffect, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import AIOrb from './AIOrb'
import Logo from './Logo'
import { useTheme } from '../context/ThemeContext'

const KEY = 'autointel:splash-seen'

/** Short branded intro, shown once per browser session and skipped in reduced-motion mode. */
export default function StartupSplash() {
  const { reducedMotion } = useTheme()
  const [show, setShow] = useState(() => {
    try {
      return !reducedMotion && !sessionStorage.getItem(KEY)
    } catch {
      return false
    }
  })

  useEffect(() => {
    if (!show) return
    try {
      sessionStorage.setItem(KEY, '1')
    } catch {
      /* ignore */
    }
    const t = setTimeout(() => setShow(false), 1500)
    return () => clearTimeout(t)
  }, [show])

  return (
    <AnimatePresence>
      {show && (
        <motion.div
          key="splash"
          initial={{ opacity: 1 }}
          exit={{ opacity: 0, transition: { duration: 0.5 } }}
          onClick={() => setShow(false)}
          className="fixed inset-0 z-[60] grid place-items-center bg-bg"
          aria-hidden="true"
        >
          <div className="flex flex-col items-center gap-8">
            <motion.div initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ duration: 0.8, ease: [0.22, 1, 0.36, 1] }}>
              <AIOrb size={120} />
            </motion.div>
            <motion.div initial={{ y: 12, opacity: 0 }} animate={{ y: 0, opacity: 1 }} transition={{ delay: 0.3, duration: 0.6 }} className="flex flex-col items-center gap-2">
              <Logo size={32} />
              <p className="text-xs font-bold tracking-[0.3em] text-soft uppercase">Predict · Prevent · Produce</p>
            </motion.div>
            <div className="h-1 w-40 overflow-hidden rounded-full bg-line">
              <motion.div className="h-full bg-brand" initial={{ width: '0%' }} animate={{ width: '100%' }} transition={{ duration: 1.3, ease: 'easeInOut' }} />
            </div>
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}
