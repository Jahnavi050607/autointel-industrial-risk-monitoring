import { useState } from 'react'
import { motion } from 'framer-motion'
import { Cpu, Mail, MapPin, Send, ShieldCheck } from 'lucide-react'
import SectionHeading from '../SectionHeading'
import GlassCard from '../GlassCard'
import GradientButton from '../GradientButton'
import ToastNotification from '../ToastNotification'
import { inView, stagger } from '../../animations/variants'
import { saveContactMessage } from '../../services/contactService'

const ROLES = [
  'Plant Manager',
  'Production Supervisor',
  'Maintenance Team',
  'Procurement & Supply Chain',
  'Quality Control',
  'Warehouse & Inventory',
  'Production Planning',
  'HR & Workforce',
  'IT / OT',
  'Sales & Customer Delivery',
  'Other',
]
const EMPTY = { name: '', email: '', organisation: '', role: '', message: '' }
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/

function validate(v) {
  const e = {}
  if (v.name.trim().length < 2) e.name = 'Please enter your name.'
  if (!EMAIL_RE.test(v.email.trim())) e.email = 'Please enter a valid email address.'
  if (!v.role) e.role = 'Please choose your role.'
  if (v.message.trim().length < 10) e.message = 'Please write at least 10 characters.'
  else if (v.message.length > 1000) e.message = 'Please keep it under 1,000 characters.'
  return e
}

const INFO = [
  { icon: Cpu, title: 'Runs on your own machines', text: 'Java Spring Boot backend and a local Ollama model. Factory data is processed through the backend.' },
  { icon: ShieldCheck, title: 'Explainable by design', text: 'Every risk shows why it was flagged, and AI text is kept separate from calculated facts.' },
  { icon: MapPin, title: 'Built for automotive plants', text: 'Body shop, paint, engine, chassis, electrical and final assembly lines.' },
]

function Field({ id, label, error, children, hint }) {
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-semibold text-ink">
        {label}
      </label>
      {children}
      {error ? (
        <p id={`${id}-error`} className="text-xs font-semibold" style={{ color: 'var(--risk-high-line)' }}>
          {error}
        </p>
      ) : (
        hint && <p className="text-xs text-soft">{hint}</p>
      )}
    </div>
  )
}

export default function ContactSection() {
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [toasts, setToasts] = useState([])

  const pushToast = (t) => {
    const id = Date.now()
    setToasts((all) => [...all, { id, ...t }])
    setTimeout(() => setToasts((all) => all.filter((x) => x.id !== id)), 5000)
  }

  const onChange = (e) => {
    const { name, value } = e.target
    setValues((v) => ({ ...v, [name]: value }))
    if (errors[name]) setErrors((er) => ({ ...er, [name]: undefined }))
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    const found = validate(values)
    setErrors(found)
    if (Object.keys(found).length) {
      document.getElementById(`contact-${Object.keys(found)[0]}`)?.focus()
      return
    }
    setSubmitting(true)
    try {
      await saveContactMessage({ ...values, name: values.name.trim(), email: values.email.trim() })
      setValues(EMPTY)
      pushToast({ type: 'success', title: 'Message saved', message: 'Stored on this device. No email is sent from this demo.' })
    } catch {
      pushToast({ type: 'error', title: 'Could not save your message', message: 'Your browser blocked local storage. Please try again.' })
    } finally {
      setSubmitting(false)
    }
  }

  const props = (name) => ({
    id: `contact-${name}`,
    name,
    value: values[name],
    onChange,
    'aria-invalid': errors[name] ? 'true' : 'false',
    'aria-describedby': errors[name] ? `contact-${name}-error` : undefined,
    className: 'field',
  })

  return (
    <section id="contact" aria-labelledby="contact-title" className="px-4 py-20 sm:px-6 lg:py-28">
      <div className="mx-auto grid max-w-7xl gap-12 lg:grid-cols-[1fr_1.15fr]">
        <div>
          <SectionHeading
            id="contact-title"
            align="left"
            label="Contact"
            icon={Mail}
            title="Let's keep your lines"
            highlight="running"
            description="Questions about AUTOINTEL, a pilot on your plant data, or feedback on the platform? Send us a note."
          />
          <motion.ul {...inView} variants={stagger(0.1)} className="mt-10 flex flex-col gap-4">
            {INFO.map(({ icon: Icon, title, text }) => (
              <GlassCard as="li" key={title} className="flex gap-4 p-5">
                <span className="icon-tile h-11 w-11 shrink-0">
                  <Icon size={20} aria-hidden="true" />
                </span>
                <div>
                  <h3 className="font-bold text-ink">{title}</h3>
                  <p className="mt-1 text-sm text-muted">{text}</p>
                </div>
              </GlassCard>
            ))}
          </motion.ul>
        </div>

        <motion.div {...inView} variants={stagger(0.1)}>
          <GlassCard className="p-6 sm:p-8">
            <form noValidate onSubmit={onSubmit} className="grid gap-5 sm:grid-cols-2" aria-label="Contact form">
              <Field id="contact-name" label="Full name" error={errors.name}>
                <input {...props('name')} autoComplete="name" placeholder="Your name" />
              </Field>
              <Field id="contact-email" label="Work email" error={errors.email}>
                <input {...props('email')} type="email" autoComplete="email" placeholder="name@company.com" />
              </Field>
              <Field id="contact-organisation" label="Organisation" hint="Optional">
                <input {...props('organisation')} autoComplete="organization" placeholder="Plant or company" />
              </Field>
              <Field id="contact-role" label="Your role" error={errors.role}>
                <select {...props('role')}>
                  <option value="">Choose a role</option>
                  {ROLES.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </select>
              </Field>
              <div className="sm:col-span-2">
                <Field id="contact-message" label="Message" error={errors.message} hint={`${values.message.length}/1000`}>
                  <textarea {...props('message')} rows={5} maxLength={1000} placeholder="How can AUTOINTEL help your plant?" className="field resize-y" />
                </Field>
              </div>
              <div className="flex flex-col gap-3 sm:col-span-2 sm:flex-row sm:items-center sm:justify-between">
                <p className="text-xs text-soft">Messages are stored in this browser; no email is sent.</p>
                <GradientButton type="submit" icon={Send} disabled={submitting}>
                  {submitting ? 'Saving...' : 'Send message'}
                </GradientButton>
              </div>
            </form>
          </GlassCard>
        </motion.div>
      </div>
      <ToastNotification toasts={toasts} onDismiss={(id) => setToasts((all) => all.filter((t) => t.id !== id))} />
    </section>
  )
}
