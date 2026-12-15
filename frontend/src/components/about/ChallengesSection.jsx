import { motion } from 'framer-motion'
import { AlertTriangle, CalendarClock, PackageX, ScanSearch, UserMinus, Wrench } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import { inView, stagger } from '../../animations/variants'

const CHALLENGES = [
  {
    icon: Wrench,
    title: 'Machine downtime',
    text: 'Overheating, abnormal vibration and overdue maintenance lead to breakdowns that stop a whole line.',
    signal: 'Temperature, vibration, maintenance gaps',
  },
  {
    icon: PackageX,
    title: 'Material shortages',
    text: 'Late supplier deliveries and stock below safety levels leave stations waiting for parts.',
    signal: 'Delivery dates, stock vs. minimum level',
  },
  {
    icon: ScanSearch,
    title: 'Quality deviations',
    text: 'Rising defect rates mean rework, scrap and units that cannot ship on time.',
    signal: 'Defect rate by line and defect type',
  },
  {
    icon: UserMinus,
    title: 'Workforce constraints',
    text: 'Absences and understaffed shifts cut line capacity, especially on skilled stations.',
    signal: 'Required vs. available workers per shift',
  },
  {
    icon: CalendarClock,
    title: 'Changing demand and schedules',
    text: 'Rush orders and shifting priorities collide with capacity, pushing delivery dates at risk.',
    signal: 'Order priority, plan vs. actual output',
  },
]

export default function ChallengesSection() {
  return (
    <section id="challenges" aria-labelledby="challenges-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto max-w-7xl">
        <SectionHeading
          id="challenges-title"
          label="Industry challenges"
          icon={AlertTriangle}
          title="Five ways production"
          highlight="gets disrupted"
          description="These are the five disruption categories AUTOINTEL is designed to watch for, each with its own early signals."
        />
        <motion.div {...inView} variants={stagger(0.08)} className="mt-14 grid gap-5 sm:grid-cols-2 lg:grid-cols-6">
          {CHALLENGES.map(({ icon: Icon, title, text, signal }, i) => (
            <GlassCard key={title} hover className={`flex flex-col p-7 lg:col-span-2 ${i === 3 ? 'lg:col-start-2' : ''}`}>
              <div className="flex items-center justify-between">
                <span className="icon-tile h-12 w-12">
                  <Icon size={22} aria-hidden="true" />
                </span>
                <span className="text-sm font-extrabold text-soft">0{i + 1}</span>
              </div>
              <h3 className="mt-5 text-lg font-bold text-ink">{title}</h3>
              <p className="mt-2 flex-1 leading-relaxed text-muted">{text}</p>
              <p className="mt-5 rounded-2xl border border-line bg-bg/40 px-3 py-2 text-xs text-muted">
                <span className="font-bold text-ink">Early signals: </span>
                {signal}
              </p>
            </GlassCard>
          ))}
        </motion.div>
      </div>
    </section>
  )
}
