import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { TOKEN_KEY } from '../services/api'
import { authApi } from '../services/endpoints'

const AuthContext = createContext(null)
const RANK = { viewer: 0, operator: 1, manager: 2, admin: 3 }

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [checking, setChecking] = useState(() => Boolean(localStorage.getItem(TOKEN_KEY)))

  useEffect(() => {
    if (!localStorage.getItem(TOKEN_KEY)) return
    authApi
      .me()
      .then(setUser)
      .catch(() => localStorage.removeItem(TOKEN_KEY))
      .finally(() => setChecking(false))
  }, [])

  useEffect(() => {
    const onLogout = () => setUser(null)
    window.addEventListener('autointel:logout', onLogout)
    return () => window.removeEventListener('autointel:logout', onLogout)
  }, [])

  const finish = useCallback((res) => {
    localStorage.setItem(TOKEN_KEY, res.token)
    setUser(res.user)
    return res
  }, [])

  const value = useMemo(
    () => ({
      user,
      checking,
      login: (email, password) => authApi.login({ email, password }).then(finish),
      signup: (body) => authApi.signup(body).then(finish),
      logout: () => {
        localStorage.removeItem(TOKEN_KEY)
        setUser(null)
      },
      can: (role) => Boolean(user) && RANK[user.role] >= RANK[role],
    }),
    [user, checking, finish],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
