import { createContext, useContext, useEffect, useState, useSyncExternalStore, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { currentIdentity, refreshSession, subscribe } from '../api/client'
import type { Identity } from '../types/models'

const AuthContext = createContext<{ user: Identity | null; loading: boolean; restoreError: string | null }>({
  user: null, loading: true, restoreError: null,
})

export function AuthProvider({ children }: { children: ReactNode }) {
  const query = useQueryClient()
  const [loading, setLoading] = useState(true)
  const [restoreError, setRestoreError] = useState<string | null>(null)
  const user = useSyncExternalStore(subscribe, currentIdentity)

  useEffect(() => {
    let active = true
    let previous = currentIdentity()
    const unsubscribe = subscribe(() => {
      const next = currentIdentity()
      if (previous?.id !== next?.id || previous?.role !== next?.role) query.clear()
      previous = next
    })
    void refreshSession().catch((error: Error) => {
      if (active) setRestoreError(error.message)
    }).finally(() => {
      if (active) setLoading(false)
    })
    return () => { active = false; unsubscribe() }
  }, [query])

  return <AuthContext.Provider value={{ user, loading, restoreError }}>{children}</AuthContext.Provider>
}

export function useAuth() { return useContext(AuthContext) }
