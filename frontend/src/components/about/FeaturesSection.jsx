import { motion } from 'framer-motion'
import { BellRing, Bot, Calculator, Gauge, History, LayoutGrid, Radar } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import { inView, stagger } from '../../animations/variants'

const FEATURES = [
  {
    icon: Gauge,
    title: 'Factory monitoring',
    text: 'Line output, machine temperature and vibration, inventory, supplier deliveries, quality and staffing, filterable by department, line and date.',
  },
  {
    icon: Radar,
    title: 'Predictive risk detection',
    text: 'Risk scores for machine health, materials, quality, workforce and scheduling, each with the reason it was flagged and a confidence level.',
  },
  {
    icon: Calculator,
    title: 'Business impact analysis',
    text: 'Units affected, downtime, orders and deliveries at risk, and estimated cost, with measured values, estimates and assumptions kept clearly apart.',
  },
  {
    icon: Bot,
    title: 'AI recommendations',
    text: 'A local AI assistant that explains risks, suggests corrective and preventive actions, names the responsible team and answers follow-up questions.',
  },
  {
    icon: BellRing,
    title: 'Alert management',
    text: 'Acknowledge, assign, add notes, escalate and resolve alerts, with every action saved to a full history.',
  },
  {
    icon: History,
    title: 'Historical reporting',
    text: 'Disruption history, risk trends, downtime and department performance, downloadable as CSV and PDF reports.',
  },
]

export default function FeaturesSection() {
  return (
    <section id="features" aria-labelledby="features-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto max-w-7xl">
        <SectionHeading
          id="features-title"
          label="Key features"
          icon={LayoutGrid}
          title="Everything a plant needs to"
          highlight="stay ahead of disruption"
          description="Six connected modules, from raw data to resolved alerts."
        />
        <motion.div {...inView} variants={stagger(0.08)} className="mt-14 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map(({ icon: Icon, title, text }) => (
            <GlassCard key={title} hover className="group relative overflow-hidden p-7">
              <div
                className="pointer-events-none absolute -top-16 -right-16 h-40 w-40 rounded-full bg-brand opacity-0 blur-3xl transition-opacity duration-500 group-hover:opacity-25"
                aria-hidden="true"
              />
              <span className="bg-brand mb-5 grid h-12 w-12 place-items-center rounded-2xl text-white shadow-[0_10px_24px_-10px_var(--glow)]">
                <Icon size={22} aria-hidden="true" />
              </span>
              <h3 className="text-lg font-bold text-ink">{title}</h3>
              <p className="mt-2 leading-relaxed text-muted">{text}</p>
            </GlassCard>
          ))}
        </motion.div>
      </div>
    </section>
  )
}
