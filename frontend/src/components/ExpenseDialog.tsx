import { useEffect, useRef, useState, type FormEvent } from 'react'
import { api, ApiError } from '../lib/api'
import { label, today } from '../lib/format'
import { useSession } from '../lib/session'
import { CATEGORIES, type ExpenseCategory, type ProjectSummary } from '../lib/types'

interface Props {
  open: boolean
  projects: ProjectSummary[]
  defaultProjectId?: number
  onClose: () => void
  onSaved: () => void
}

/** Log an expense. Attaching a receipt lets AI fill the form; the person checks it before submitting. */
export function ExpenseDialog({ open, projects, defaultProjectId, onClose, onSaved }: Props) {
  const { token } = useSession()
  const ref = useRef<HTMLDialogElement>(null)
  const fileRef = useRef<HTMLInputElement>(null)
  const [projectId, setProjectId] = useState<number | ''>(defaultProjectId ?? '')
  const [description, setDescription] = useState('')
  const [vendor, setVendor] = useState('')
  const [category, setCategory] = useState<ExpenseCategory>('MATERIALS')
  const [amount, setAmount] = useState('')
  const [date, setDate] = useState(today())
  const [receiptKey, setReceiptKey] = useState<string | null>(null)
  const [receiptName, setReceiptName] = useState<string | null>(null)
  const [scanning, setScanning] = useState(false)
  const [scanNote, setScanNote] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    const d = ref.current
    if (!d) return
    if (open && !d.open) {
      setProjectId(defaultProjectId ?? (projects.length === 1 ? projects[0].id : ''))
      setDescription(''); setVendor(''); setCategory('MATERIALS'); setAmount(''); setDate(today())
      setReceiptKey(null); setReceiptName(null); setScanNote(null); setError(null); setFieldErrors({})
      d.showModal()
    }
    if (!open && d.open) d.close()
  }, [open, defaultProjectId, projects])

  async function scan(file: File) {
    setScanning(true); setScanNote(null); setError(null)
    try {
      const res = await api.uploadReceipt(token, file)
      setReceiptKey(res.receiptKey)
      setReceiptName(file.name)
      const x = res.extracted
      if (x) {
        if (x.vendor) setVendor(x.vendor)
        if (x.amount) setAmount(String(x.amount))
        if (x.date) setDate(x.date)
        if (x.description) setDescription(x.description)
        setCategory(x.category)
        setScanNote('Filled from the receipt. Check every field before you submit.')
      } else {
        setScanNote(res.aiMessage ?? 'Receipt attached. Fill in the details below.')
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not upload the receipt')
    } finally {
      setScanning(false)
    }
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (projectId === '') { setFieldErrors({ project: 'Choose a project' }); return }
    setSaving(true); setError(null); setFieldErrors({})
    try {
      await api.submitExpense(token, projectId, {
        description, vendor, category, amount: Number(amount), expenseDate: date, receiptKey,
      })
      onSaved()
      onClose()
    } catch (err) {
      if (err instanceof ApiError) setFieldErrors(err.fieldErrors)
      setError(err instanceof Error ? err.message : 'Could not submit the expense')
    } finally {
      setSaving(false)
    }
  }

  return (
    <dialog ref={ref} onClose={onClose} aria-labelledby="expense-title">
      <form className="dialog-body" onSubmit={submit}>
        <div className="panel-head" style={{ marginBottom: 0 }}>
          <h2 id="expense-title">Log an expense</h2>
          <button type="button" className="ghost" onClick={onClose}>Cancel</button>
        </div>

        <div className={`dropzone ${scanning ? 'busy' : ''}`} onClick={() => !scanning && fileRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => { e.preventDefault(); const f = e.dataTransfer.files[0]; if (f) void scan(f) }}
          role="button" tabIndex={0}
          onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') fileRef.current?.click() }}>
          <input ref={fileRef} type="file" hidden accept="image/jpeg,image/png,image/webp,application/pdf"
            onChange={(e) => { const f = e.target.files?.[0]; if (f) void scan(f); e.target.value = '' }} />
          {scanning ? <strong>Reading the receipt…</strong>
            : receiptName ? <span><strong>{receiptName}</strong> attached. Choose another to replace it.</span>
            : <span><strong>Add a receipt photo or PDF</strong> and AI fills in the form.</span>}
          {scanning && <div className="scanning" style={{ marginTop: 10 }} />}
        </div>
        {scanNote && <p className="small"><span className="ai-tag">AI</span> {scanNote}</p>}

        <label className="field">Project
          <select value={projectId} onChange={(e) => setProjectId(e.target.value === '' ? '' : Number(e.target.value))} required>
            <option value="">Choose a project</option>
            {projects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
          {fieldErrors.project && <span className="field-error">{fieldErrors.project}</span>}
        </label>
        <label className="field">What was it for?
          <input value={description} onChange={(e) => setDescription(e.target.value)} required maxLength={255} />
          {fieldErrors.description && <span className="field-error">{fieldErrors.description}</span>}
        </label>
        <div className="grid-2">
          <label className="field">Vendor
            <input value={vendor} onChange={(e) => setVendor(e.target.value)} maxLength={160} />
          </label>
          <label className="field">Category
            <select value={category} onChange={(e) => setCategory(e.target.value as ExpenseCategory)}>
              {CATEGORIES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
            </select>
          </label>
          <label className="field">Amount (EGP)
            <input type="number" min="0.01" step="0.01" inputMode="decimal" value={amount}
              onChange={(e) => setAmount(e.target.value)} required />
            {fieldErrors.amount && <span className="field-error">{fieldErrors.amount}</span>}
          </label>
          <label className="field">Date
            <input type="date" value={date} max={today()} onChange={(e) => setDate(e.target.value)} required />
          </label>
        </div>
        {error && <p role="alert" className="error">{error}</p>}
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="submit" className="primary" disabled={saving || scanning}>{saving ? 'Submitting…' : 'Submit for approval'}</button>
        </div>
      </form>
    </dialog>
  )
}
