import { useState, useEffect, useCallback } from 'react'
import { authService, languageService } from '../services'
import { setLanguageCatalog } from '../utils/dataHelpers'
import { AuthContext } from './authContextDef'

export function AuthProvider({ children }) {
  const [user, setUser]       = useState(null)
  const [loading, setLoading] = useState(true)

  // On mount: if a token exists, rehydrate and verify active session via /auth/me.
  useEffect(() => {
    let active = true
    const token = localStorage.getItem('vlab_token')
    if (!token) {
      localStorage.removeItem('vlab_user')
      setUser(null)
      setLoading(false)
      return () => { active = false }
    }

    authService.me()
      .then((res) => {
        if (!active) return
        const freshUser = res?.data ?? res
        if (freshUser) {
          localStorage.setItem('vlab_user', JSON.stringify(freshUser))
          setUser(freshUser)
        } else {
          localStorage.removeItem('vlab_token')
          localStorage.removeItem('vlab_user')
          setUser(null)
        }
      })
      .catch(() => {
        if (!active) return
        localStorage.removeItem('vlab_token')
        localStorage.removeItem('vlab_user')
        setUser(null)
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => { active = false }
  }, [])

  // Once a user session is active, seed the live language catalog so
  // getLanguageName() uses real backend IDs (no-op in DEMO_MODE — mock catalog is used).
  useEffect(() => {
    if (!user) return
    languageService.getAll()
      .then(r => setLanguageCatalog(r.data ?? r))
      .catch(() => { /* non-fatal — falls back to mock catalog */ })
  }, [user])

  // POST /auth/login → { user: UserDTO, token }
  const login = useCallback(async (credentials) => {
    const { user, token } = await authService.login(credentials)
    localStorage.setItem('vlab_token', token)
    localStorage.setItem('vlab_user', JSON.stringify(user))
    setUser(user)
    return user
  }, [])

  // POST /auth/logout → 204
  const logout = useCallback(async () => {
    try { await authService.logout() } catch { /* ignore */ }
    localStorage.removeItem('vlab_token')
    localStorage.removeItem('vlab_user')
    setUser(null)
  }, [])

  // Update user in state + localStorage (called after profile edits)
  const updateUser = useCallback((updates) => {
    setUser(prev => {
      if (!prev) return prev
      const updated = { ...prev, ...updates }
      localStorage.setItem('vlab_user', JSON.stringify(updated))
      return updated
    })
  }, [])

  const value = { user, loading, login, logout, updateUser, isAuthenticated: !!user }

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  )
}
