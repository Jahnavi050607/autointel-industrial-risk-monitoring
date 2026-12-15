import { motion } from 'framer-motion'
import { fadeUp } from '../animations/variants'

/** Frosted translucent card. `hover` adds a gentle lift; `variants` lets parents stagger it. */
export default function GlassCard({ as = 'div', hover = false, className = '', children, variants = fadeUp, ...rest }) {
  const Component = motion[as] ?? motion.div
  return (
    <Component
      variants={variants}
      whileHover={hover ? { y: -6, transition: { duration: 0.25 } } : undefined}
      className={`glass rounded-3xl ${hover ? 'transition-shadow duration-300 hover:shadow-[var(--shadow-lg)]' : ''} ${className}`}
      {...rest}
    >
      {children}
    </Component>
  )
}
