import { useEffect } from 'react'
import Icon from './Icon'

type Props = { message: string; tone: 'error' | 'done'; onClose: () => void }

const SHOWN_MS = 5000

/** 오류는 읽고 대응해야 하므로 직접 닫을 때까지 남긴다. */
export default function Toast({ message, tone, onClose }: Props) {
  useEffect(() => {
    if (tone === 'error') return
    const timer = setTimeout(onClose, SHOWN_MS)
    return () => clearTimeout(timer)
  }, [tone, onClose])

  return (
    <div className={`toast toast-${tone}`} role={tone === 'error' ? 'alert' : undefined}>
      <Icon name={tone === 'error' ? 'alert' : 'check'} />
      <p>{message}</p>
      <button type="button" aria-label="알림 닫기" onClick={onClose}>
        <Icon name="close" size={18} />
      </button>
    </div>
  )
}
