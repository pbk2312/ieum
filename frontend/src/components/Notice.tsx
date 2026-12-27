type Props = {
  message: string
  tone?: 'error' | 'done'
}

export default function Notice({ message, tone = 'error' }: Props) {
  return (
    <div className={`notice notice-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <p>{message}</p>
    </div>
  )
}
