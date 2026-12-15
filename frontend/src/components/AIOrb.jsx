/** Glowing blue-cyan-violet AI core with orbit rings. Pure CSS, so it is light to render. */
export default function AIOrb({ size = 180, className = '', label = 'AI core' }) {
  return (
    <div className={`relative ${className}`} style={{ width: size, height: size }} role="img" aria-label={label}>
      {/* soft glow */}
      <div className="anim-breathe absolute -inset-[18%] rounded-full bg-brand opacity-40 blur-3xl" />
      {/* orbit rings */}
      <div
        className="anim-spin-slow absolute -inset-[14%] rounded-full border border-dashed"
        style={{ borderColor: 'color-mix(in srgb, var(--c2) 45%, transparent)' }}
      >
        <span className="absolute top-1/2 -left-1.5 h-3 w-3 -translate-y-1/2 rounded-full bg-[var(--c1)] shadow-[0_0_12px_var(--c1)]" />
      </div>
      <div
        className="anim-spin-reverse absolute -inset-[4%] rounded-full border"
        style={{ borderColor: 'color-mix(in srgb, var(--c3) 35%, transparent)' }}
      >
        <span className="absolute -top-1 left-1/2 h-2 w-2 -translate-x-1/2 rounded-full bg-[var(--c3)] shadow-[0_0_10px_var(--c3)]" />
      </div>
      {/* sphere */}
      <div className="absolute inset-[8%] overflow-hidden rounded-full shadow-[0_20px_60px_-10px_var(--glow)]">
        <div
          className="anim-spin absolute -inset-1/4"
          style={{ background: 'conic-gradient(from 0deg, var(--c1), var(--c2), var(--c3), var(--c4), var(--c1))' }}
        />
        <div
          className="absolute inset-0"
          style={{
            background:
              'radial-gradient(circle at 32% 28%, rgba(255,255,255,0.95) 0%, rgba(255,255,255,0.35) 22%, transparent 48%), radial-gradient(circle at 70% 80%, rgba(15,23,42,0.35), transparent 60%)',
          }}
        />
        {/* neural grid inside the sphere */}
        <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full opacity-50" aria-hidden="true">
          <g stroke="white" strokeWidth="0.6" fill="none" opacity="0.7">
            <ellipse cx="50" cy="50" rx="46" ry="18" />
            <ellipse cx="50" cy="50" rx="18" ry="46" />
            <path d="M22 34 L50 50 L78 30 M30 72 L50 50 L74 70" />
          </g>
          <g fill="white">
            <circle cx="22" cy="34" r="2" />
            <circle cx="78" cy="30" r="2" />
            <circle cx="30" cy="72" r="2" />
            <circle cx="74" cy="70" r="2" />
            <circle cx="50" cy="50" r="3.4" />
          </g>
        </svg>
      </div>
    </div>
  )
}
