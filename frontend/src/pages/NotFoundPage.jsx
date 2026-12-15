import { useNavigate } from 'react-router-dom'
import { Home } from 'lucide-react'
import AIOrb from '../components/AIOrb'
import GradientButton from '../components/GradientButton'

export default function NotFoundPage() {
  const navigate = useNavigate()
  return (
    <section className="grid min-h-[80vh] place-items-center px-4 pt-28 text-center">
      <div className="flex flex-col items-center gap-6">
        <AIOrb size={110} />
        <p className="section-label">Error 404</p>
        <h1 className="text-4xl font-extrabold text-ink sm:text-5xl">
          This page is <span className="text-gradient">not on the line</span>
        </h1>
        <p className="max-w-md text-muted">The page you opened does not exist. Check the address or go back.</p>
        <GradientButton iconLeft={Home} onClick={() => navigate('/')}>
          Back to home
        </GradientButton>
      </div>
    </section>
  )
}
