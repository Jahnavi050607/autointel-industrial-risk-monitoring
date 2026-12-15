import { useCallback, useEffect, useRef, useState } from 'react'
import { errorMessage } from '../services/api'

/** Runs an async loader and tracks loading / error / data. Re-runs when deps change. */
export function useApi(loader, deps = []) {
  const [state, setState] = useState({ data: null, loading: true, error: null })
  const latest = useRef(0)
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const fn = useCallback(loader, deps)

  const reload = useCallback(async () => {
    const id = ++latest.current
    setState((s) => ({ ...s, loading: true, error: null }))
    try {
      const data = await fn()
      if (id === latest.current) setState({ data, loading: false, error: null })
    } catch (e) {
      if (id === latest.current) setState((s) => ({ ...s, loading: false, error: errorMessage(e) }))
    }
  }, [fn])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    reload()
  }, [reload])

  return { ...state, reload, setData: (data) => setState((s) => ({ ...s, data })) }
}
