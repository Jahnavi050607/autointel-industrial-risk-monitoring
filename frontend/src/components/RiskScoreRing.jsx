import { motion } from 'framer-motion'
import { riskLevel } from '../utils/risk'

const COLORS = { low: 'var(--risk-low-line)', medium: 'var(--risk-med-line)', high: 'var(--risk-high-line)' }

/** Animated circular risk score with an optional inner confidence ring. */
export default function RiskScoreRing({ score = 0, confidence, size = 160, label = 'Risk score' }) {
  const level = riskLevel(score)
  const stroke = 10
  const r = (size - stroke) / 2
  const c = 2 * Math.PI * r
  const ri = r - 16
  const ci = 2 * Math.PI * ri
  return (
    <div className="relative" style={{ width: size, height: size }} role="img" aria-label={`${label} ${score} of 100, ${level} risk`}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="var(--border)" strokeWidth={stroke} />
        <motion.circle
          cx={size / 2}
          cy={size / 2}
          r={r}
          fill="none"
          stroke={COLORS[level]}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={c}
          initial={{ strokeDashoffset: c }}
          whileInView={{ strokeDashoffset: c * (1 - score / 100) }}
          viewport={{ once: true }}
          transition={{ duration: 1.6, ease: [0.22, 1, 0.36, 1] }}
        />
        {confidence != null && (
          <>
            <circle cx={size / 2} cy={size / 2} r={ri} fill="none" stroke="var(--border)" strokeWidth={4} />
            <motion.circle
              cx={size / 2}
              cy={size / 2}
              r={ri}
              fill="none"
              stroke="var(--c3)"
              strokeWidth={4}
              strokeLinecap="round"
              strokeDasharray={ci}
              initial={{ strokeDashoffset: ci }}
              whileInView={{ strokeDashoffset: ci * (1 - confidence / 100) }}
              viewport={{ once: true }}
              transition={{ duration: 1.6, delay: 0.3, ease: [0.22, 1, 0.36, 1] }}
            />
          </>
        )}
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        <span className={`${size < 110 ? 'text-xl' : 'text-3xl'} font-extrabold text-ink`}>{score}</span>
        {size >= 110 && <span className="text-[10px] font-bold tracking-[0.16em] text-soft uppercase">{label}</span>}
        {confidence != null && <span className="mt-0.5 text-[11px] font-semibold text-muted">{confidence}% confidence</span>}
      </div>
    </div>
  )
}
