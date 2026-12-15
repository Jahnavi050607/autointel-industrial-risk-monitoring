import { useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion, useInView } from 'framer-motion'
import { Bot, BrainCircuit, Database, Lightbulb, Sparkles } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import RiskScanner from '../RiskScanner'
import RiskScoreRing from '../RiskScoreRing'
import RiskBadge from '../RiskBadge'
import { fadeUp, inView, scaleIn, stagger } from '../../animations/variants'
import { useTheme } from '../../context/ThemeContext'

const PILLARS = [
  {
    icon: Database,
    title: 'Factory data',
    text: 'CSV records from production, machines, maintenance, suppliers, inventory, quality, workforce and orders are validated and linked by shared IDs.',
  },
  {
    icon: BrainCircuit,
    title: 'Machine learning + rules',
    text: 'Isolation Forest spots abnormal machine behaviour, Random Forest and XGBoost score disruption and delay risk, and clear rules catch low stock, overdue maintenance and short-staffed shifts.',
  },
  {
    icon: Sparkles,
    title: 'Generative AI',
    text: 'A local Llama model running in Ollama explains each risk in plain language and suggests actions. It only uses the calculated results, so it cannot invent figures.',
  },
]

function TypingBubble() {
  const ref = useRef(null)
  const seen = useInView(ref, { once: true, amount: 0.6 })
  const { reducedMotion } = useTheme()
  const [stillTyping, setStillTyping] = useState(true)
  const typing = stillTyping && !reducedMotion

  useEffect(() => {
    if (!seen || reducedMotion) return
    const t = setTimeout(() => setStillTyping(false), 1800)
    return () => clearTimeout(t)
  }, [seen, reducedMotion])

  return (
    <div ref={ref} className="glass-strong w-full rounded-3xl p-4">
      <div className="flex items-center gap-2">
        <span className="bg-brand grid h-8 w-8 place-items-center rounded-xl text-white">
          <Bot size={16} aria-hidden="true" />
        </span>
        <span className="text-sm font-bold text-ink">AUTOINTEL Assistant</span>
        <span className="ml-auto text-[10px] font-bold tracking-[0.14em] text-soft uppercase">Preview</span>
      </div>
      <div className="mt-3 min-h-[68px] text-sm leading-relaxed text-muted" aria-live="polite">
        <AnimatePresence mode="wait">
          {typing ? (
            <motion.div key="dots" exit={{ opacity: 0 }} className="flex items-center gap-1.5 pt-2" aria-label="Assistant is typing">
              {[0, 1, 2].map((i) => (
                <span key={i} className="typing-dot h-2 w-2 rounded-full bg-[var(--c2)]" style={{ animationDelay: `${i * 0.15}s` }} />
              ))}
            </motion.div>
          ) : (
            <motion.p key="msg" initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }}>
              <span className="font-semibold text-ink">Why it was flagged:</span> vibration on this machine is well above its normal range and its service
              is overdue. <span className="font-semibold text-ink">Suggested action:</span> Maintenance to inspect before the next shift.
            </motion.p>
          )}
        </AnimatePresence>
      </div>
    </div>
  )
}

export default function SolutionSection() {
  return (
    <section id="solution" aria-labelledby="solution-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto grid max-w-7xl items-center gap-14 lg:grid-cols-2">
        <div>
          <SectionHeading
            id="solution-title"
            align="left"
            label="Our solution"
            icon={Lightbulb}
            title="Data, machine learning and"
            highlight="generative AI"
            after="working together"
            description="AUTOINTEL turns raw factory records into explained, prioritised risks. The backend calculates every number; the AI only explains it."
          />
          <motion.ol {...inView} variants={stagger(0.12)} className="mt-10 flex flex-col gap-4">
            {PILLARS.map(({ icon: Icon, title, text }, i) => (
              <GlassCard as="li" key={title} className="flex gap-4 p-5">
                <span className="icon-tile h-11 w-11 shrink-0">
                  <Icon size={20} aria-hidden="true" />
                </span>
                <div>
                  <h3 className="font-bold text-ink">
                    <span className="mr-2 text-soft">{i + 1}.</span>
                    {title}
                  </h3>
                  <p className="mt-1 text-sm leading-relaxed text-muted">{text}</p>
                </div>
              </GlassCard>
            ))}
          </motion.ol>
        </div>

        <motion.div {...inView} variants={stagger(0.15)} className="flex flex-col items-center gap-6">
          <motion.div variants={scaleIn} className="glass relative w-full max-w-[480px] rounded-[2rem] p-6 sm:p-8">
            <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
              <span className="text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Risk Scanner</span>
              <RiskBadge level="high" />
            </div>
            <div className="mx-auto w-full max-w-[320px]">
              <RiskScanner size={320}>
                <div className="glass-strong grid place-items-center rounded-full p-3">
                  <RiskScoreRing score={78} confidence={82} size={150} />
                </div>
              </RiskScanner>
            </div>
            <div className="mt-4 flex flex-wrap justify-center gap-2">
              <RiskBadge level="low">Low &lt; 40</RiskBadge>
              <RiskBadge level="medium">Medium 40 to 69</RiskBadge>
              <span className="risk-high inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-bold">
                <span className="h-1.5 w-1.5 rounded-full bg-[var(--risk-high-line)]" aria-hidden="true" />
                High 70+
              </span>
            </div>
            <p className="mt-4 text-center text-xs text-soft">
              Example only, to show how risks are presented. Real scores are on the AI Risk Detection page.
            </p>
          </motion.div>
          <motion.div variants={fadeUp} className="w-full max-w-[480px]">
            <TypingBubble />
          </motion.div>
        </motion.div>
      </div>
    </section>
  )
}
