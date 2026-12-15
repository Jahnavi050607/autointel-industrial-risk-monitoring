import { Component } from 'react'
import { AlertTriangle, RefreshCw } from 'lucide-react'

/** Catches rendering errors so one broken widget never blanks the whole app. */
export default class ErrorBoundary extends Component {
  state = { error: null }

  static getDerivedStateFromError(error) {
    return { error }
  }

  componentDidCatch(error, info) {
    console.error('AUTOINTEL page error:', error, info.componentStack)
  }

  render() {
    if (!this.state.error) return this.props.children
    return (
      <div className="glass mx-auto my-10 flex max-w-lg flex-col items-center gap-3 rounded-3xl p-8 text-center" role="alert">
        <span className="risk-high grid h-12 w-12 place-items-center rounded-2xl">
          <AlertTriangle size={22} aria-hidden="true" />
        </span>
        <p className="font-bold text-ink">This page hit an unexpected error</p>
        <p className="text-sm text-muted">{String(this.state.error.message || this.state.error)}</p>
        <button type="button" onClick={() => this.setState({ error: null })} className="glass inline-flex items-center gap-2 rounded-2xl px-4 py-2 text-sm font-bold text-ink">
          <RefreshCw size={15} aria-hidden="true" /> Try again
        </button>
      </div>
    )
  }
}
