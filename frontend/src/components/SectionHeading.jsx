import { motion } from 'framer-motion'
import { fadeUp, inView, stagger } from '../animations/variants'

/** Uppercase label + large title (with optional gradient phrase) + supporting text. */
export default function SectionHeading({ label, icon: Icon, title, highlight, after, description, align = 'center', id }) {
  const centered = align === 'center'
  return (
    <motion.div
      {...inView}
      variants={stagger(0.1)}
      className={`flex flex-col gap-4 ${centered ? 'mx-auto max-w-3xl items-center text-center' : 'max-w-2xl items-start'}`}
    >
      {label && (
        <motion.span variants={fadeUp} className="section-label">
          {Icon && <Icon size={14} strokeWidth={2.4} aria-hidden="true" />}
          {label}
        </motion.span>
      )}
      <motion.h2
        id={id}
        variants={fadeUp}
        className="text-3xl leading-[1.12] font-extrabold tracking-tight text-balance text-ink sm:text-4xl lg:text-[2.75rem]"
      >
        {title} {highlight && <span className="text-gradient">{highlight}</span>} {after}
      </motion.h2>
      {description && (
        <motion.p variants={fadeUp} className="text-base leading-relaxed text-pretty text-muted sm:text-lg">
          {description}
        </motion.p>
      )}
    </motion.div>
  )
}
