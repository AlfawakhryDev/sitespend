import { useEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { api } from './lib/api'
import { SessionProvider, useSession } from './lib/session'
import { Approvals } from './pages/Approvals'
import { Ask } from './pages/Ask'
import { AcceptInvite, Login, Signup } from './pages/Auth'
import { Expenses } from './pages/Expenses'
import { Overview } from './pages/Overview'
import { ProjectDetail, Projects } from './pages/Projects'
import { Team } from './pages/Team'

function AppRoutes() {
  const { session, token } = useSession()
  const [pending, setPending] = useState(0)
  const [tick, setTick] = useState(0)
  const reviewer = session && session.user.role !== 'SITE_MANAGER'

  useEffect(() => {
    if (!reviewer) return
    api.pending(token).then((p) => setPending(p.length)).catch(() => setPending(0))
  }, [reviewer, token, tick])

  const changed = () => setTick((t) => t + 1)

  if (!session) {
    return (
      <Routes>
        <Route path="/signup" element={<Signup />} />
        <Route path="/invite" element={<AcceptInvite />} />
        <Route path="*" element={<Login />} />
      </Routes>
    )
  }
  return (
    <Routes>
      <Route element={<Layout pendingCount={pending} />}>
        <Route index element={<Overview onChanged={changed} />} />
        <Route path="projects" element={<Projects />} />
        <Route path="projects/:id" element={<ProjectDetail onChanged={changed} />} />
        <Route path="expenses" element={<Expenses onChanged={changed} />} />
        {reviewer && <Route path="approvals" element={<Approvals onChanged={changed} />} />}
        <Route path="ask" element={<Ask />} />
        <Route path="team" element={<Team />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}

export default function App() {
  return (
    <SessionProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </SessionProvider>
  )
}
