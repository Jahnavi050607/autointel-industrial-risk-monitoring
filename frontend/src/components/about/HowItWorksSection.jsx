import { motion } from 'framer-motion'
import { BrainCircuit, FileSpreadsheet, LayoutDashboard, Sparkles, Terminal, Workflow } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import { ease, fadeUp, inView, stagger } from '../../animations/variants'


const STEPS = [
  {
    icon: FileSpreadsheet,
    title: 'CSV Dataset',
    text: 'Factory records are uploaded and checked for missing values, invalid dates and duplicates.',
    tech: 'CSV Files',
  },
  {
    icon: Terminal,
    title: 'Java Data Processing',
    text: 'Factory records are parsed, cleaned, validated, normalized and linked using shared IDs.',
    tech: 'Java · Spring Boot · Apache Commons CSV',
  },
  {
    icon: BrainCircuit,
    title: 'ML Risk Detection',
    text: 'Machine learning models and business rules calculate risk scores and identify potential factory issues.',
    tech: 'Isolation Forest · Random Forest · Gradient Boosting',
  },
  {
    icon: Sparkles,
    title: 'Ollama Recommendations',
    text: 'A local LLM explains detected risks and generates actionable recommendations using backend results.',
    tech: 'Llama 3.1 8B · Ollama',
  },
  {
    icon: LayoutDashboard,
    title: 'AUTOINTEL Dashboard',
    text: 'Teams monitor production, machine health, risks, financial impact and alerts through one interactive dashboard.',
    tech: 'React · Recharts',
  },
]


export default function HowItWorksSection() {
  return (
    <section id="how-it-works" aria-labelledby="how-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto max-w-7xl">
        <SectionHeading
          id="how-title"
          label="How it works"
          icon={Workflow}
          title="From spreadsheet to"
          highlight="decision"
          after="in five steps"
          description="A transparent pipeline: Java processes factory data, machine learning detects operational risks, and local AI generates actionable recommendations."
        />

        <div className="relative mt-16">
          {/* Desktop: horizontal track */}
          <div className="absolute top-[34px] right-[10%] left-[10%] hidden h-1 rounded-full bg-line lg:block" aria-hidden="true">
            <motion.div
              className="h-full origin-left rounded-full bg-brand"
              initial={{ scaleX: 0 }}
              whileInView={{ scaleX: 1 }}
              viewport={{ once: true, amount: 0.5 }}
              transition={{ duration: 1.6, ease }}
            />
            <span className="anim-flow-dot absolute top-1/2 h-3 w-3 -translate-x-1/2 -translate-y-1/2 rounded-full bg-white shadow-[0_0_12px_4px_var(--glow)]" />
          </div>
          {/* Mobile: vertical track */}
          <div className="absolute top-4 bottom-4 left-[33px] w-1 rounded-full bg-line lg:hidden" aria-hidden="true">
            <motion.div
              className="w-full origin-top rounded-full bg-brand"
              style={{ height: '100%' }}
              initial={{ scaleY: 0 }}
              whileInView={{ scaleY: 1 }}
              viewport={{ once: true, amount: 0.2 }}
              transition={{ duration: 1.6, ease }}
            />
            <span className="anim-flow-dot-y absolute left-1/2 h-3 w-3 -translate-x-1/2 -translate-y-1/2 rounded-full bg-white shadow-[0_0_12px_4px_var(--glow)]" />
          </div>

          <motion.ol {...inView} variants={stagger(0.18)} className="relative grid gap-6 lg:grid-cols-5 lg:gap-5">
            {STEPS.map(({ icon: Icon, title, text, tech }, i) => (
              <motion.li key={title} variants={fadeUp} className="flex gap-5 lg:flex-col lg:items-center lg:text-center">
                <motion.div
                  whileHover={{ scale: 1.06, rotate: -3 }}
                  className="bg-brand relative z-10 grid h-[70px] w-[70px] shrink-0 place-items-center rounded-3xl text-white shadow-[0_14px_30px_-10px_var(--glow)] ring-4 ring-[var(--bg)]"
                >
                  <Icon size={28} aria-hidden="true" />
                  <span className="glass-strong absolute -top-2 -right-2 grid h-6 w-6 place-items-center rounded-full text-[11px] font-extrabold text-ink">
                    {i + 1}
                  </span>
                </motion.div>
                <div className="glass flex-1 rounded-3xl p-5 lg:w-full">
                  <h3 className="font-bold text-ink">{title}</h3>
                  <p className="mt-1.5 text-sm leading-relaxed text-muted">{text}</p>
                  <p className="mt-3 text-[11px] font-bold tracking-wide" style={{ color: 'var(--label)' }}>
                    {tech}
                  </p>
                </div>
              </motion.li>
            ))}
          </motion.ol>
        </div>
      </div>
    </section>
  )
}
