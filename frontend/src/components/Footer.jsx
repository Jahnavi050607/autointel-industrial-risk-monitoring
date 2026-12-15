import { ArrowUp } from 'lucide-react'
import Logo from './Logo'
import { NAV_LINKS } from './navLinks'
import { useScrollTo } from '../hooks/useScrollTo'

const YEAR = new Date().getFullYear()

const MORE = [
  { id: 'challenges', label: 'Industry Challenges' },
  { id: 'solution', label: 'Our Solution' },
  { id: 'stakeholders', label: 'Stakeholders' },
]

export default function Footer() {
  const scrollTo = useScrollTo()
  const link = (item) => (
    <li key={item.id}>
      <a
        href={`#${item.id}`}
        onClick={(e) => {
          e.preventDefault()
          scrollTo(item.id)
        }}
        className="text-sm text-muted transition-colors hover:text-ink"
      >
        {item.label}
      </a>
    </li>
  )

  return (
    <footer className="px-4 pb-8 sm:px-6">
      <div className="glass mx-auto max-w-7xl rounded-[2rem] p-8 sm:p-10">
        <div className="grid gap-10 md:grid-cols-[1.4fr_1fr_1fr]">
          <div className="flex flex-col gap-4">
            <Logo />
            <p className="max-w-sm text-sm leading-relaxed text-muted">
              AI-powered production disruption prediction and prevention for automobile manufacturing.
            </p>
            <p className="text-gradient text-sm font-extrabold tracking-[0.2em] uppercase">Predict. Prevent. Produce.</p>
          </div>
          <nav aria-label="Footer">
            <p className="mb-4 text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Navigate</p>
            <ul className="flex flex-col gap-2.5">{NAV_LINKS.map(link)}</ul>
          </nav>
          <div>
            <p className="mb-4 text-[11px] font-bold tracking-[0.16em] text-soft uppercase">Learn more</p>
            <ul className="flex flex-col gap-2.5">{MORE.map(link)}</ul>
          </div>
        </div>
        <div className="mt-10 flex flex-col items-start justify-between gap-4 border-t border-line pt-6 sm:flex-row sm:items-center">
          <p className="text-xs text-soft">© {YEAR} AUTOINTEL. Built for the TCS Hackathon.</p>
          <button
            type="button"
            onClick={() => scrollTo('home')}
            className="glass inline-flex items-center gap-2 rounded-2xl px-4 py-2 text-xs font-bold text-ink"
          >
            Back to top <ArrowUp size={14} aria-hidden="true" />
          </button>
        </div>
      </div>
    </footer>
  )
}
