import { useEffect, useRef, type FormEvent, type ReactNode, type RefObject } from 'react'

type Props = {
  title: string
  action: string
  busyAction: string
  busy: boolean
  disabled?: boolean
  /** 지우거나 되돌릴 수 없는 동작이면 true 다. */
  danger?: boolean
  /** 없으면 열기 직전에 초점이 있던 곳으로 돌아간다. */
  returnFocus?: RefObject<HTMLElement | null>
  onSubmit: () => void
  onClose: () => void
  children: ReactNode
}

export default function Dialog({
  title,
  action,
  busyAction,
  busy,
  disabled = false,
  danger = false,
  returnFocus,
  onSubmit,
  onClose,
  children,
}: Props) {
  const dialog = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const element = dialog.current
    const opener = returnFocus?.current ?? (document.activeElement as HTMLElement | null)
    element?.showModal()
    return () => {
      element?.close()
      // 대화상자가 떠 있는 동안에는 뒤쪽 요소가 초점을 받지 못한다
      const target = opener?.isConnected ? opener : document.querySelector('main')
      target?.focus({ preventScroll: true })
    }
  }, [returnFocus])

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!busy) onSubmit()
  }

  return (
    <dialog
      ref={dialog}
      aria-labelledby="dialog-title"
      onCancel={(event) => {
        event.preventDefault()
        if (!busy) onClose()
      }}
      onClose={() => {
        // Esc 를 거듭 누르면 브라우저가 cancel 을 막아도 닫는다. 이 이벤트는 늦게 와서 이미 다시 열렸을 수 있다
        const element = dialog.current
        if (!element || element.open) return
        if (busy) element.showModal()
        else onClose()
      }}
    >
      <form onSubmit={submit} noValidate>
        <h2 id="dialog-title">{title}</h2>
        {children}
        <div className="dialog-actions">
          <button type="button" className="button secondary" disabled={busy} onClick={onClose}>
            취소
          </button>
          <button
            type="submit"
            className={danger ? 'button danger' : 'button primary'}
            disabled={busy || disabled}
            aria-busy={busy}
          >
            {busy ? busyAction : action}
          </button>
        </div>
      </form>
    </dialog>
  )
}
