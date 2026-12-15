/** Fixed page background: soft colour blobs, a faint blueprint grid and circuit-style connected nodes. */
export default function FactoryBackground() {
  return (
    <div className="pointer-events-none fixed inset-0 -z-10 overflow-hidden" aria-hidden="true">
      <div
        className="absolute inset-0"
        style={{
          backgroundImage:
            'linear-gradient(var(--pattern) 1px, transparent 1px), linear-gradient(90deg, var(--pattern) 1px, transparent 1px)',
          backgroundSize: '56px 56px',
          maskImage: 'radial-gradient(ellipse at 50% 20%, black 30%, transparent 75%)',
          WebkitMaskImage: 'radial-gradient(ellipse at 50% 20%, black 30%, transparent 75%)',
        }}
      />
      <div className="absolute -top-40 -left-32 h-[520px] w-[520px] rounded-full blur-3xl" style={{ background: 'var(--blob-1)' }} />
      <div className="absolute top-[30%] -right-40 h-[560px] w-[560px] rounded-full blur-3xl" style={{ background: 'var(--blob-2)' }} />
      <div className="absolute bottom-[-200px] left-[20%] h-[480px] w-[480px] rounded-full blur-3xl" style={{ background: 'var(--blob-3)' }} />
      <svg className="absolute top-24 right-0 h-[420px] w-[640px] opacity-60" viewBox="0 0 640 420" fill="none">
        <g stroke="var(--pattern)" strokeWidth="1.5">
          <path d="M40 60 H220 V160 H360 M360 160 V300 H560 M220 160 L120 300 H40 M560 300 V80 H460" />
          <path d="M460 80 H360 V20" />
        </g>
        <g fill="var(--pattern)">
          {[
            [40, 60],
            [220, 60],
            [360, 160],
            [360, 300],
            [560, 300],
            [120, 300],
            [560, 80],
            [460, 80],
            [360, 20],
          ].map(([x, y]) => (
            <circle key={`${x}-${y}`} cx={x} cy={y} r="5" />
          ))}
        </g>
      </svg>
    </div>
  )
}
