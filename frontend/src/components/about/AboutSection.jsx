import { motion } from 'framer-motion'
import { AlarmClockCheck, Factory, Info, TrendingDown, X, Check } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import { fadeUp, inView, stagger } from '../../animations/variants'

const BLOCKS = [
  {
    icon: Factory,
    title: 'What AUTOINTEL does',
    text: 'It brings production, machine, maintenance, material, inventory, quality, workforce and order data into one place, checks it for problems, and flags the lines, machines and orders most likely to be disrupted.',
  },
  {
    icon: TrendingDown,
    title: 'Why disruptions matter',
    text: 'One stopped machine or late part can ripple down an assembly line: lost units, idle crews, overtime, missed delivery dates and unhappy customers. In automotive plants the costs build quickly.',
  },
  {
    icon: AlarmClockCheck,
    title: 'Why early detection wins',
    text: 'Most disruptions give warning signs first: rising vibration, slipping supplier dates, low stock, falling yield. Catching them hours or days earlier turns an emergency into a planned fix.',
  },
]

const REACTIVE = ['Problems found after the line stops', 'Data spread across teams and files', 'Decisions based on guesswork under pressure']
const PREDICTIVE = ['Risks flagged while there is still time', 'One shared view of factory health', 'Clear, explained next steps for each team']

export default function AboutSection() {
  return (
    <section id="about" aria-labelledby="about-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto max-w-7xl">
        <SectionHeading
          id="about-title"
          label="About AUTOINTEL"
          icon={Info}
          title="From reacting to disruptions to"
          highlight="preventing them"
          description="AUTOINTEL is a production disruption prediction and prevention platform built for automobile manufacturing teams."
        />

        <motion.div {...inView} variants={stagger(0.12)} className="mt-14 grid gap-5 md:grid-cols-3">
          {BLOCKS.map(({ icon: Icon, title, text }) => (
            <GlassCard key={title} hover className="p-7">
              <span className="icon-tile mb-5 h-12 w-12">
                <Icon size={22} aria-hidden="true" />
              </span>
              <h3 className="text-lg font-bold text-ink">{title}</h3>
              <p className="mt-2 leading-relaxed text-muted">{text}</p>
            </GlassCard>
          ))}
        </motion.div>

        <motion.div {...inView} variants={stagger(0.12)} className="mt-6 grid gap-5 md:grid-cols-2">
          <GlassCard className="p-7">
            <p className="text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Without early warning</p>
            <ul className="mt-4 flex flex-col gap-3">
              {REACTIVE.map((t) => (
                <li key={t} className="flex items-start gap-3 text-muted">
                  <span className="risk-high mt-0.5 grid h-6 w-6 shrink-0 place-items-center rounded-lg">
                    <X size={14} aria-hidden="true" />
                  </span>
                  {t}
                </li>
              ))}
            </ul>
          </GlassCard>
          <motion.div variants={fadeUp} className="relative overflow-hidden rounded-3xl p-[1px]">
            <div className="absolute inset-0 bg-brand opacity-70" aria-hidden="true" />
            <div className="glass-strong relative h-full rounded-[calc(1.5rem-1px)] p-7">
              <p className="text-[11px] font-bold tracking-[0.16em] uppercase" style={{ color: 'var(--label)' }}>
                With AUTOINTEL
              </p>
              <ul className="mt-4 flex flex-col gap-3">
                {PREDICTIVE.map((t) => (
                  <li key={t} className="flex items-start gap-3 font-medium text-ink">
                    <span className="risk-low mt-0.5 grid h-6 w-6 shrink-0 place-items-center rounded-lg">
                      <Check size={14} aria-hidden="true" />
                    </span>
                    {t}
                  </li>
                ))}
              </ul>
            </div>
          </motion.div>
        </motion.div>
      </div>
    </section>
  )
}
