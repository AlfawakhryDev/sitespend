import { useState } from 'react'
import { api } from '../lib/api'
import { useSession } from '../lib/session'

/** Receipts are private: each view asks the API for a link that expires in five minutes. */
export function ReceiptLink({ id }: { id: number }) {
  const { token } = useSession()
  const [busy, setBusy] = useState(false)
  async function open() {
    setBusy(true)
    const tab = window.open('', '_blank')
    try {
      const { url } = await api.receiptUrl(token, id)
      if (tab) tab.location.href = url
    } catch {
      tab?.close()
    } finally {
      setBusy(false)
    }
  }
  return <button className="ghost small" onClick={open} disabled={busy}>View receipt</button>
}
