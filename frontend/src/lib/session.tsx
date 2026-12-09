import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { loadSession, saveSession, setUnauthorizedHandler } from './api'
import type { Session } from './types'

interface SessionValue {
  session: Session | null
  token: string
  signIn: (s: Session) => void
  signOut: () => void
}

const SessionContext = createContext<SessionValue | null>(null)

export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(loadSession)

  const signIn = useCallback((s: Session) => {
    saveSession(s)
    setSession(s)
  }, [])
  const signOut = useCallback(() => {
    saveSession(null)
    setSession(null)
  }, [])

  useEffect(() => setUnauthorizedHandler(signOut), [signOut])

  const value = useMemo(() => ({ session, token: session?.token ?? '', signIn, signOut }), [session, signIn, signOut])
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}

export function useSession(): SessionValue {
  const ctx = useContext(SessionContext)
  if (!ctx) throw new Error('useSession outside SessionProvider')
  return ctx
}

/** Loads data for the signed-in user and reloads on demand. */
export function useLoad<T>(load: (token: string) => Promise<T>, deps: unknown[] = []) {
  const { token } = useSession()
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let live = true
    load(token)
      .then((d) => { if (live) { setData(d); setError(null) } })
      .catch((e: Error) => { if (live) setError(e.message) })
    return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token, version, ...deps])

  return { data, error, reload: () => setVersion((v) => v + 1) }
}
