import type { ReactNode } from 'react'

type ControlProps = { id: string; 'aria-invalid': boolean; 'aria-describedby': string }

type Props = {
  id: string
  label: string
  optional?: boolean
  help: string
  /** 있으면 도움말 자리에 대신 보여 준다. */
  error?: string | null
  children: (control: ControlProps) => ReactNode
}

export default function Field({ id, label, optional = false, help, error, children }: Props) {
  const helpId = `${id}-help`
  return (
    <div className="field">
      <label htmlFor={id}>
        {label}
        {optional && <span className="optional"> (선택)</span>}
      </label>
      {children({ id, 'aria-invalid': Boolean(error), 'aria-describedby': helpId })}
      <p id={helpId} className={error ? 'help error' : 'help'} aria-live="polite">
        {error || help}
      </p>
    </div>
  )
}
