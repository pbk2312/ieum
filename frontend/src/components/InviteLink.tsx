import { useRef } from 'react'
import Icon from './Icon'
import type { Notify } from './Shell'

type Props = { code: string; notify: Notify; onReissue?: () => void }

export default function InviteLink({ code, notify, onReissue }: Props) {
  const input = useRef<HTMLInputElement>(null)
  const url = `${location.origin}/invite/${code}`

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(url)
      notify('초대 링크를 복사했습니다.')
    } catch {
      input.current?.select()
      notify('링크를 복사하지 못했습니다. 링크를 선택해 직접 복사하세요.', 'error')
    }
  }

  return (
    <section className="invite-box" aria-labelledby="invite-title">
      <h2 id="invite-title">초대 링크</h2>
      <p className="muted">링크를 아는 사람은 누구나 참여할 수 있어요.</p>
      <input
        ref={input}
        readOnly
        value={url}
        aria-labelledby="invite-title"
        onFocus={(event) => event.target.select()}
      />
      <div className="invite-actions">
        <button type="button" className="button secondary" onClick={copy}>
          <Icon name="link" size={18} />
          링크 복사
        </button>
        {onReissue && (
          <button type="button" className="button quiet" onClick={onReissue}>
            재발급
          </button>
        )}
      </div>
    </section>
  )
}
