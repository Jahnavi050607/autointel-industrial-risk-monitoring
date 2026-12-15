import { useEffect } from 'react'
import Hero from '../components/about/Hero'
import AboutSection from '../components/about/AboutSection'
import ChallengesSection from '../components/about/ChallengesSection'
import SolutionSection from '../components/about/SolutionSection'
import FeaturesSection from '../components/about/FeaturesSection'
import HowItWorksSection from '../components/about/HowItWorksSection'
import StakeholdersSection from '../components/about/StakeholdersSection'
import ContactSection from '../components/about/ContactSection'

export default function AboutPage() {
  // Support direct links such as /#features.
  useEffect(() => {
    document.title = 'AUTOINTEL | Predict. Prevent. Produce.'
    const id = window.location.hash.slice(1)
    if (id) setTimeout(() => document.getElementById(id)?.scrollIntoView({ block: 'start' }), 100)
  }, [])

  return (
    <>
      <Hero />
      <AboutSection />
      <ChallengesSection />
      <SolutionSection />
      <FeaturesSection />
      <HowItWorksSection />
      <StakeholdersSection />
      <ContactSection />
    </>
  )
}
