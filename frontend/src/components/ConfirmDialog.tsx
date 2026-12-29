import { useState } from 'react'
import { errorMessage } from '../api/response'
import Dialog from './Dialog'

export type Confirmation = {
  title: string
  message: string
  action: string
  busyAction: string
  run: () => Promise<void>
}

export default function ConfirmDialog({
  title,
  message,
  action,
  busyAction,
  run,
  onClose,
}: Confirmation & { onClose: () => void }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const submit = async () => {
    setBusy(true)
    setError('')
    try {
      await run()
      onClose()
    } catch (reason) {
      setError(errorMessage(reason))
      setBusy(false)
    }
  }

  return (
    <Dialog title={title} action={action} busyAction={busyAction} busy={busy} onSubmit={submit} onClose={onClose}>
      <p>{message}</p>
      {error && (
        <p className="help error" role="alert">
          {error}
        </p>
      )}
    </Dialog>
  )
}
