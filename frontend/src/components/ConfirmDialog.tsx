import { useState } from 'react'
import { errorMessage } from '../api/response'
import Dialog from './Dialog'
import Notice from './Notice'

export type Confirmation = {
  title: string
  message: string
  action: string
  busyAction: string
  danger?: boolean
  run: () => Promise<void>
}

export default function ConfirmDialog({
  title,
  message,
  action,
  busyAction,
  danger,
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
    <Dialog
      title={title}
      action={action}
      busyAction={busyAction}
      busy={busy}
      danger={danger}
      onSubmit={submit}
      onClose={onClose}
    >
      <p className="dialog-message">{message}</p>
      {error && <Notice message={error} />}
    </Dialog>
  )
}
