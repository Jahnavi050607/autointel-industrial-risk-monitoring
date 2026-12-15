import { motion } from 'framer-motion'
import { ArrowRight, Boxes, BrainCircuit, Database, ShieldCheck, Sparkles, Users } from 'lucide-react'
import GradientButton from '../GradientButton'
import FactoryIllustration from '../FactoryIllustration'
import AIOrb from '../AIOrb'
import { fadeUp, scaleIn, stagger } from '../../animations/variants'
import { useCountUp } from '../../hooks/useCountUp'
import { useScrollTo } from '../../hooks/useScrollTo'
import { useNavigate } from 'react-router-dom'

// Facts about the platform design (not factory metrics), so they are safe to show before data is loaded.
const FACTS = [
  { value: 5, label: 'Disruption categories', icon: ShieldCheck },
  { value: 8, label: 'Factory data domains', icon: Database },
  { value: 3, label: 'ML models + rules', icon: BrainCircuit },
  { value: 10, label: 'Stakeholder teams', icon: Users },
]

function Fact({ value, label, icon: Icon }) {
  const [ref, n] = useCountUp(value)
  return (
    <motion.div variants={fadeUp} className="glass flex items-center gap-3 rounded-2xl px-4 py-3">
      <span className="icon-tile h-9 w-9 shrink-0">
        <Icon size={17} aria-hidden="true" />
      </span>
      <div>
        <p ref={ref} className="text-xl leading-none font-extrabold text-ink">
          {n}
        </p>
        <p className="mt-1 text-xs font-medium text-soft">{label}</p>
      </div>
    </motion.div>
  )
}

const CHIPS = [
  { label: 'Machine health', status: 'Monitored', color: 'var(--risk-low-line)', pos: 'left-3 top-16 sm:-left-6', cls: '' },
  { label: 'Material flow', status: 'Watch', color: 'var(--risk-med-line)', pos: 'right-3 top-6 sm:-right-5', cls: '' },
  { label: 'Quality gate', status: 'Alert', color: 'var(--risk-high-line)', pos: 'right-6 bottom-16 sm:-right-4', cls: 'anim-critical' },
]

export default function Hero() {
  const scrollTo = useScrollTo()
  const navigate = useNavigate()
  return (
    <section id="home" aria-labelledby="hero-title" className="relative px-4 pt-32 pb-20 sm:px-6 lg:pt-40 lg:pb-28">
      <div className="mx-auto grid max-w-7xl items-center gap-14 lg:grid-cols-[1.05fr_1fr] lg:gap-10">
        <motion.div initial="hidden" animate="show" variants={stagger(0.12, 0.15)} className="flex flex-col items-start gap-6">
          <motion.span variants={fadeUp} className="section-label">
            <Sparkles size={14} aria-hidden="true" /> AI for automobile manufacturing
          </motion.span>
          <motion.h1
            id="hero-title"
            variants={fadeUp}
            className="text-[2.75rem] leading-[1.02] font-extrabold tracking-tight text-ink sm:text-6xl lg:text-7xl"
          >
            Predict. Prevent.
            <br />
            <span className="text-gradient">Produce.</span>
          </motion.h1>
          <motion.p variants={fadeUp} className="max-w-xl text-lg leading-relaxed text-muted">
            AUTOINTEL reads your factory&apos;s operational data, spots the early signals of a{' '}
            <span className="font-semibold text-ink">production disruption</span>, estimates the business impact, and explains
            what to do next with <span className="text-gradient font-semibold">AI-powered recommendations</span>.
          </motion.p>
          <motion.div variants={fadeUp} className="flex w-full flex-col gap-3 sm:w-auto sm:flex-row">
            <GradientButton icon={ArrowRight} onClick={() => navigate('/app')}>
              Explore Platform
            </GradientButton>
            <GradientButton variant="secondary" iconLeft={Boxes} onClick={() => scrollTo('features')}>
              Discover Features
            </GradientButton>
          </motion.div>
          <motion.div variants={stagger(0.08)} className="mt-4 grid w-full grid-cols-2 gap-3 sm:grid-cols-4">
            {FACTS.map((f) => (
              <Fact key={f.label} {...f} />
            ))}
          </motion.div>
        </motion.div>

        <motion.div initial="hidden" animate="show" variants={scaleIn} className="relative mx-auto w-full max-w-[620px]">
          <div className="glass relative overflow-hidden rounded-[2rem] p-3 sm:p-5">
            <div className="flex items-center justify-between px-2 pb-2">
              <div className="flex items-center gap-1.5" aria-hidden="true">
                <span className="h-2.5 w-2.5 rounded-full bg-[var(--risk-high-line)] opacity-70" />
                <span className="h-2.5 w-2.5 rounded-full bg-[var(--risk-med-line)] opacity-70" />
                <span className="h-2.5 w-2.5 rounded-full bg-[var(--risk-low-line)] opacity-70" />
              </div>
              <span className="text-[10px] font-bold tracking-[0.18em] text-soft uppercase">Factory Pulse</span>
            </div>
            <FactoryIllustration className="h-auto w-full" />
            <p className="px-2 pt-1 text-[11px] text-soft">Illustration. Live line status is on the dashboard.</p>
          </div>

          <div className="anim-float absolute -top-10 -left-4 hidden sm:block lg:-left-10">
            <AIOrb size={92} />
          </div>

          {CHIPS.map((chip, i) => (
            <motion.div
              key={chip.label}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.8 + i * 0.15, duration: 0.5 }}
              className={`glass-strong absolute ${chip.pos} hidden items-center gap-2 rounded-2xl px-3 py-2 sm:flex ${chip.cls}`}
            >
              <span className="relative flex h-2.5 w-2.5">
                <span className="anim-ping-html absolute inline-flex h-full w-full rounded-full" style={{ background: chip.color }} />
                <span className="relative inline-flex h-2.5 w-2.5 rounded-full" style={{ background: chip.color }} />
              </span>
              <span className="text-xs font-bold text-ink">{chip.label}</span>
              <span className="text-xs text-soft">{chip.status}</span>
            </motion.div>
          ))}
        </motion.div>
      </div>
    </section>
  )
}
