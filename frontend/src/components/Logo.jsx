import { useId } from 'react'

/** AUTOINTEL mark: a hexagonal gear (factory) with an AI core at its centre. */
export function LogoMark({ size = 36, className = '' }) {
  const id = useId()
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" className={className} aria-hidden="true">
      <defs>
        <linearGradient id={`${id}-g`} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" style={{ stopColor: 'var(--c1)' }} />
          <stop offset=".5" style={{ stopColor: 'var(--c2)' }} />
          <stop offset="1" style={{ stopColor: 'var(--c3)' }} />
        </linearGradient>
      </defs>
      <rect width="64" height="64" rx="18" fill={`url(#${id}-g)`} />
      <path d="M32 12 49 22v20L32 52 15 42V22z" fill="none" stroke="#fff" strokeWidth="3.5" strokeLinejoin="round" />
      <circle cx="32" cy="32" r="6.5" fill="#fff" />
      <path
        d="M32 18v7M32 39v7M20 25l6 3.5M38 35.5l6 3.5M20 39l6-3.5M38 28.5l6-3.5"
        stroke="#fff"
        strokeWidth="2.5"
        strokeLinecap="round"
      />
    </svg>
  )
}

export default function Logo({ size = 36, showText = true }) {
  return (
    <span className="inline-flex items-center gap-2.5">
      <LogoMark size={size} />
      {showText && (
        <span className="text-[17px] font-extrabold tracking-[0.08em] text-ink">
          AUTO<span className="text-gradient">INTEL</span>
        </span>
      )}
    </span>
  )
}
