import { motion } from 'framer-motion'
import {
  Building2,
  ClipboardList,
  Cpu,
  HardHat,
  PackageSearch,
  ShieldCheck,
  Truck,
  UsersRound,
  Warehouse,
  Wrench,
  Handshake,
} from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import { inView, stagger } from '../../animations/variants'

const STAKEHOLDERS = [
  { icon: Building2, title: 'Plant Manager', text: 'One view of plant-wide risk and cost.' },
  { icon: HardHat, title: 'Production Supervisor', text: 'Line-level alerts before a shift slips.' },
  { icon: Wrench, title: 'Maintenance Team', text: 'Machines to service first, and why.' },
  { icon: Truck, title: 'Procurement & Supply Chain', text: 'Late deliveries and supplier risk.' },
  { icon: ShieldCheck, title: 'Quality Control', text: 'Defect trends by line and type.' },
  { icon: Warehouse, title: 'Warehouse & Inventory', text: 'Stock below safe levels, early.' },
  { icon: ClipboardList, title: 'Production Planning', text: 'Schedule conflicts and capacity gaps.' },
  { icon: UsersRound, title: 'HR & Workforce', text: 'Shifts at risk of understaffing.' },
  { icon: Cpu, title: 'IT / OT', text: 'Data quality and system health.' },
  { icon: PackageSearch, title: 'Sales & Customer Delivery', text: 'Orders and delivery dates at risk.' },
]

export default function StakeholdersSection() {
  return (
    <section id="stakeholders" aria-labelledby="stakeholders-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto max-w-7xl">
        <SectionHeading
          id="stakeholders-title"
          label="Stakeholders"
          icon={Handshake}
          title="Built for"
          highlight="every team"
          after="on the shop floor and beyond"
          description="Each alert is routed to the team that can act on it."
        />
        <motion.ul {...inView} variants={stagger(0.05)} className="mt-14 grid grid-cols-1 gap-4 min-[420px]:grid-cols-2 md:grid-cols-3 lg:grid-cols-5">
          {STAKEHOLDERS.map(({ icon: Icon, title, text }) => (
            <GlassCard as="li" key={title} hover className="flex flex-col gap-3 p-5">
              <span className="icon-tile h-11 w-11">
                <Icon size={20} aria-hidden="true" />
              </span>
              <h3 className="text-[15px] leading-snug font-bold text-ink">{title}</h3>
              <p className="text-sm leading-relaxed text-muted">{text}</p>
            </GlassCard>
          ))}
        </motion.ul>
      </div>
    </section>
  )
}
