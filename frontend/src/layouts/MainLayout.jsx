import { motion } from 'framer-motion'
import { Outlet, useLocation } from 'react-router-dom'
import Navbar from '../components/Navbar'
import Footer from '../components/Footer'
import FactoryBackground from '../components/FactoryBackground'
import { pageTransition } from '../animations/variants'

/** Public site layout: background, navbar, animated page content, footer. */
export default function MainLayout() {
  const location = useLocation()
  return (
    <div className="relative min-h-screen">
      <a href="#main" className="sr-only z-50 rounded-xl bg-surface-strong px-4 py-2 focus:not-sr-only focus:fixed focus:top-3 focus:left-3">
        Skip to content
      </a>
      <FactoryBackground />
      <Navbar />
      <motion.main id="main" key={location.pathname} {...pageTransition}>
        <Outlet />
      </motion.main>
      <Footer />
    </div>
  )
}
