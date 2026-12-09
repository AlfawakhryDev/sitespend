import { useState, type FormEvent } from 'react'
import { api } from '../lib/api'
import { useLoad, useSession } from '../lib/session'

const SUGGESTIONS = [
  'Which project will run out of budget first?',
  'What did we spend on materials last month?',
  'Who are our top three vendors by spend?',
  'What is waiting for approval and how much is it?',
]

export function Ask() {
  const { token } = useSession()
  const status = useLoad(api.aiStatus)
  const [question, setQuestion] = useState('')
  const [turns, setTurns] = useState<{ q: string; a: string; failed?: boolean }[]>([])
  const [busy, setBusy] = useState(false)

  async function ask(q: string) {
    if (!q.trim()) return
    setBusy(true); setQuestion('')
    try {
      const { answer } = await api.ask(token, q)
      setTurns((t) => [...t, { q, a: answer }])
    } catch (e) {
      setTurns((t) => [...t, { q, a: e instanceof Error ? e.message : 'No answer right now', failed: true }])
    } finally {
      setBusy(false)
      status.reload()
    }
  }

  return (
    <>
      <div className="page-head">
        <div><h1>Ask about your spend</h1>
          <p>Answers come only from your company's projects and expenses, with the figures used.</p></div>
      </div>
      <section className="panel">
        <div className="chat" aria-live="polite">
          {turns.length === 0 && (
            <div className="suggestions">
              {SUGGESTIONS.map((s) => <button key={s} onClick={() => ask(s)} disabled={busy}>{s}</button>)}
            </div>
          )}
          {turns.map((t, i) => (
            <div key={i} className="chat">
              <div className="bubble q">{t.q}</div>
              <div className={`bubble a ${t.failed ? 'error' : ''}`}>{t.a}</div>
            </div>
          ))}
          {busy && <div className="scanning" />}
        </div>
        <form className="row" style={{ marginTop: 18 }} onSubmit={(e: FormEvent) => { e.preventDefault(); void ask(question) }}>
          <input style={{ flex: 1 }} value={question} maxLength={500} onChange={(e) => setQuestion(e.target.value)}
            placeholder="Ask a question about budgets, vendors or projects" aria-label="Your question" />
          <button type="submit" className="primary" disabled={busy || !question.trim()}>Ask</button>
        </form>
        {status.data && (
          <p className="small muted" style={{ marginTop: 10 }}>
            {status.data.companyCallsToday} of {status.data.companyDailyLimit} AI requests used today.
          </p>
        )}
      </section>
    </>
  )
}
