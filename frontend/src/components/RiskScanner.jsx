import { useId } from 'react'

/** Rotating dashed rings with a scanning beam. Children are centred inside. */
export default function RiskScanner({ size = 340, children }) {
  const id = useId()
  return (
    <div className="relative" style={{ width: size, height: size, maxWidth: '100%', aspectRatio: '1' }}>
      <svg viewBox="0 0 200 200" className="absolute inset-0 h-full w-full" aria-hidden="true">
        <defs>
          <linearGradient id={`${id}-beam`} x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" style={{ stopColor: 'var(--c2)', stopOpacity: 0 }} />
            <stop offset="1" style={{ stopColor: 'var(--c2)', stopOpacity: 0.5 }} />
          </linearGradient>
        </defs>
        <g className="anim-spin-slow spin-self">
          <circle cx="100" cy="100" r="96" fill="none" stroke="var(--c1)" strokeOpacity=".45" strokeDasharray="2 6" />
        </g>
        <g className="anim-spin-reverse spin-self">
          <circle cx="100" cy="100" r="82" fill="none" stroke="var(--c3)" strokeOpacity=".4" strokeDasharray="14 10" strokeWidth="1.5" />
        </g>
        <g className="anim-spin spin-self">
          <circle cx="100" cy="100" r="68" fill="none" stroke="var(--c2)" strokeOpacity=".35" strokeDasharray="40 20 4 20" />
        </g>
        {/* scanning beam: a wedge that sweeps around */}
        <g className="anim-spin" style={{ transformOrigin: '100px 100px', animationDuration: '5s' }}>
          <path d="M100 100 L196 100 A96 96 0 0 0 183 52 Z" fill={`url(#${id}-beam)`} />
        </g>
        {/* tick marks */}
        {Array.from({ length: 24 }).map((_, i) => (
          <line
            key={i}
            x1="100"
            y1="2"
            x2="100"
            y2={i % 6 === 0 ? 10 : 6}
            stroke="var(--soft)"
            strokeOpacity=".5"
            transform={`rotate(${i * 15} 100 100)`}
          />
        ))}
      </svg>
      <div className="absolute inset-0 grid place-items-center">{children}</div>
    </div>
  )
}
