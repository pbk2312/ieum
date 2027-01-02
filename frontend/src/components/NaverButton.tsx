import { useEffect, useState, type MouseEvent } from 'react'
import { LOGIN_URL } from '../api/auth'
import { rememberReturnPath } from '../returnPath'

export default function NaverButton() {
  const [leaving, setLeaving] = useState(false)

  // 뒤로 가기로 돌아오면 브라우저가 이동 중이던 화면을 그대로 되살린다
  useEffect(() => {
    const reset = () => setLeaving(false)
    addEventListener('pageshow', reset)
    return () => removeEventListener('pageshow', reset)
  }, [])

  const leave = (event: MouseEvent) => {
    if (leaving) {
      event.preventDefault()
      return
    }
    rememberReturnPath(location.pathname)
    if (!event.metaKey && !event.ctrlKey && !event.shiftKey) setLeaving(true)
  }

  return (
    <a className="button naver large" href={LOGIN_URL} aria-disabled={leaving} onClick={leave}>
      <svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
        <path fill="currentColor" d="M16.273 12.845 7.376 0H0v24h7.726V11.156L16.624 24H24V0h-7.727z" />
      </svg>
      <span aria-live="polite">{leaving ? '네이버로 이동하는 중' : '네이버로 로그인'}</span>
    </a>
  )
}
