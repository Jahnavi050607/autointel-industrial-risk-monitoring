import { useState } from 'react'
import { motion } from 'framer-motion'
import { ArrowRight, Eye, EyeOff, LogIn, UserPlus } from 'lucide-react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import AIOrb from '../components/AIOrb'
import Logo from '../components/Logo'
import FactoryBackground from '../components/FactoryBackground'
import GradientButton from '../components/GradientButton'
import ThemeSwitcher from '../components/ThemeSwitcher'
import { useAuth } from '../context/AuthContext'
import { errorMessage } from '../services/api'
import { fadeUp, stagger } from '../animations/variants'

const DEPARTMENTS = ['Plant Management', 'Production', 'Maintenance', 'Procurement & Supply Chain', 'Quality Control', 'Warehouse & Inventory', 'Production Planning', 'HR & Workforce', 'IT / OT', 'Sales & Customer Delivery']

function validate(mode, v) {
  const e = {}
  if (mode === 'signup' && v.full_name.trim().length < 2) e.full_name = 'Please enter your full name.'
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(v.email.trim())) e.email = 'Please enter a valid email address.'
  if (mode === 'signup') {
    if (v.password.length < 8) e.password = 'Use at least 8 characters.'
    else if (!/[A-Za-z]/.test(v.password) || !/\d/.test(v.password)) e.password = 'Use at least one letter and one number.'
    if (v.confirm !== v.password) e.confirm = 'Passwords do not match.'
  } else if (!v.password) e.password = 'Please enter your password.'
  return e
}

export default function AuthPage({ mode = 'login' }) {
  const { user, login, signup } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [v, setV] = useState({ full_name: '', email: '', password: '', confirm: '', department: '' })
  const [errors, setErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [busy, setBusy] = useState(false)
  const [show, setShow] = useState(false)
  const isSignup = mode === 'signup'

  if (user) return <Navigate to={location.state?.from || '/app'} replace />

  const onChange = (e) => {
    setV({ ...v, [e.target.name]: e.target.value })
    setErrors({ ...errors, [e.target.name]: undefined })
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    const found = validate(mode, v)
    setErrors(found)
    setServerError('')
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      if (isSignup) await signup({ full_name: v.full_name.trim(), email: v.email.trim(), password: v.password, department: v.department || null })
      else await login(v.email.trim(), v.password)
      navigate(location.state?.from || '/app', { replace: true })
    } catch (err) {
      setServerError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const field = (name, label, props = {}) => (
    <label htmlFor={`auth-${name}`} className="flex flex-col gap-1.5 text-sm font-semibold text-ink">
      {label}
      <input id={`auth-${name}`} name={name} value={v[name]} onChange={onChange} aria-invalid={errors[name] ? 'true' : 'false'} className="field" {...props} />
      {errors[name] && (
        <span className="text-xs" style={{ color: 'var(--risk-high-line)' }}>
          {errors[name]}
        </span>
      )}
    </label>
  )

  return (
    <div className="relative grid min-h-screen lg:grid-cols-2">
      <FactoryBackground />
      <div className="absolute top-4 right-4 z-10">
        <ThemeSwitcher />
      </div>
      <div className="relative hidden flex-col justify-between p-10 lg:flex">
        <Link to="/" aria-label="AUTOINTEL home">
          <Logo />
        </Link>
        <div className="flex flex-col items-start gap-8">
          <AIOrb size={150} />
          <h1 className="text-5xl leading-tight font-extrabold tracking-tight text-ink">
            Predict. Prevent. <span className="text-gradient">Produce.</span>
          </h1>
          <p className="max-w-md text-lg text-muted">Sign in to see factory risks, their business impact and AI-explained actions for every team.</p>
        </div>
        <p className="text-xs text-soft">Passwords are stored as bcrypt hashes. Sessions use signed tokens.</p>
      </div>
      <div className="flex items-center justify-center px-4 py-20">
        <motion.form initial="hidden" animate="show" variants={stagger(0.06)} onSubmit={onSubmit} noValidate className="glass-strong w-full max-w-md rounded-[2rem] p-7 sm:p-9" aria-label={isSignup ? 'Create account' : 'Sign in'}>
          <Link to="/" className="mb-6 inline-block lg:hidden" aria-label="AUTOINTEL home">
            <Logo />
          </Link>
          <motion.h2 variants={fadeUp} className="text-2xl font-extrabold text-ink">
            {isSignup ? 'Create your account' : 'Welcome back'}
          </motion.h2>
          <motion.p variants={fadeUp} className="mt-1 text-sm text-muted">
            {isSignup ? 'The first account becomes the administrator.' : 'Sign in to the AUTOINTEL platform.'}
          </motion.p>
          {serverError && (
            <p role="alert" className="risk-high mt-5 rounded-2xl px-4 py-3 text-sm font-semibold">
              {serverError}
            </p>
          )}
          <motion.div variants={fadeUp} className="mt-6 flex flex-col gap-4">
            {isSignup && field('full_name', 'Full name', { autoComplete: 'name', placeholder: 'Your name' })}
            {field('email', 'Work email', { type: 'email', autoComplete: 'email', placeholder: 'name@company.com' })}
            {isSignup && (
              <label htmlFor="auth-department" className="flex flex-col gap-1.5 text-sm font-semibold text-ink">
                Department <span className="-mt-1 text-xs font-normal text-soft">Optional</span>
                <select id="auth-department" name="department" value={v.department} onChange={onChange} className="field">
                  <option value="">Choose a department</option>
                  {DEPARTMENTS.map((d) => (
                    <option key={d}>{d}</option>
                  ))}
                </select>
              </label>
            )}
            <div className="relative">
              {field('password', 'Password', { type: show ? 'text' : 'password', autoComplete: isSignup ? 'new-password' : 'current-password', placeholder: isSignup ? 'At least 8 characters' : '' })}
              <button type="button" onClick={() => setShow((s) => !s)} className="absolute top-[34px] right-3 rounded-lg p-1.5 text-soft hover:text-ink" aria-label={show ? 'Hide password' : 'Show password'}>
                {show ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
            {isSignup && field('confirm', 'Confirm password', { type: show ? 'text' : 'password', autoComplete: 'new-password' })}
          </motion.div>
          <motion.div variants={fadeUp} className="mt-7">
            <GradientButton type="submit" className="w-full" iconLeft={isSignup ? UserPlus : LogIn} disabled={busy}>
              {busy ? 'Please wait...' : isSignup ? 'Create account' : 'Sign in'}
            </GradientButton>
          </motion.div>
          <p className="mt-6 text-center text-sm text-muted">
            {isSignup ? 'Already have an account?' : 'New to AUTOINTEL?'}{' '}
            <Link to={isSignup ? '/login' : '/signup'} state={location.state} className="inline-flex items-center gap-1 font-bold text-[var(--label)] hover:underline">
              {isSignup ? 'Sign in' : 'Create an account'} <ArrowRight size={14} aria-hidden="true" />
            </Link>
          </p>
          {!isSignup && <p className="mt-3 text-center text-xs text-soft">Forgot your password? Ask an administrator to reset your account on the Users & Roles page.</p>}
        </motion.form>
      </div>
    </div>
  )
}
