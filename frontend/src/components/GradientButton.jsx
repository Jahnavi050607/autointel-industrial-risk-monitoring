import { motion } from 'framer-motion'

/**
 * Primary (gradient + shine) or secondary (glass) button.
 * Always pass a real onClick, href or type="submit": no decorative buttons.
 */
export default function GradientButton({ variant = 'primary', icon: Icon, iconLeft: IconLeft, className = '', children, href, ...rest }) {
  const base =
    'inline-flex items-center justify-center gap-2 rounded-2xl px-6 py-3.5 text-sm font-bold tracking-wide select-none cursor-pointer disabled:cursor-not-allowed disabled:opacity-60'
  const styles =
    variant === 'primary'
      ? 'btn-shine bg-brand text-white shadow-[0_12px_30px_-10px_var(--glow)]'
      : 'glass text-ink hover:border-[color-mix(in_srgb,var(--c2)_45%,transparent)]'
  const Component = href ? motion.a : motion.button
  return (
    <Component
      href={href}
      whileHover={{ y: -2 }}
      whileTap={{ scale: 0.97 }}
      transition={{ type: 'spring', stiffness: 400, damping: 22 }}
      className={`${base} ${styles} ${className}`}
      {...(href ? {} : { type: rest.type ?? 'button' })}
      {...rest}
    >
      {IconLeft && <IconLeft size={18} aria-hidden="true" />}
      {children}
      {Icon && <Icon size={18} aria-hidden="true" />}
    </Component>
  )
}
