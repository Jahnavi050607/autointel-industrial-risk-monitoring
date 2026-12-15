import { motion } from 'framer-motion'
import { fadeUp } from '../animations/variants'
import { KindBadge } from './app/ui'

/** KPI tile. `tone` tints the icon: brand | low | medium | high. */
export default function StatCard({ icon: Icon, label, value, hint, tone = 'brand', kind }) {
  const toneCls = { brand: 'icon-tile', low: 'risk-low', medium: 'risk-medium', high: 'risk-high' }[tone]
  return (
    <motion.div variants={fadeUp} whileHover={{ y: -4 }} className="glass flex flex-col gap-3 rounded-3xl p-5">
      <div className="flex items-center justify-between gap-2">
        <span className={`grid h-10 w-10 place-items-center rounded-2xl ${toneCls}`}>
          <Icon size={19} aria-hidden="true" />
        </span>
        {kind && <KindBadge kind={kind} />}
      </div>
      <div>
        <p className="text-2xl leading-tight font-extrabold tracking-tight text-ink">{value}</p>
        <p className="mt-0.5 text-xs font-semibold text-muted">{label}</p>
        {hint && <p className="mt-1 text-[11px] text-soft">{hint}</p>}
      </div>
    </motion.div>
  )
}
