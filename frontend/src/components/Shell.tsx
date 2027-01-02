import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import { flushSync } from 'react-dom'
import { logout } from '../api/auth'
import type { Member } from '../api/members'
import { errorMessage } from '../api/response'
import { navigate } from '../route'
import Logo from './Logo'
import NicknameDialog from './NicknameDialog'
import ProfileMenu from './ProfileMenu'
import Toast from './Toast'

export type Notify = (message: string, tone?: 'error' | 'done') => void

type Props = {
  member: Member
  onChange: (member: Member | null) => void
  children: (notify: Notify) => ReactNode
}

export default function Shell({ member, onChange, children }: Props) {
  const trigger = useRef<HTMLButtonElement>(null)
  const [renaming, setRenaming] = useState(false)
  const [notice, setNotice] = useState<{ key: number; message: string; tone: 'error' | 'done' } | null>(null)
  const notify: Notify = (message, tone = 'done') =>
    // 같은 문구가 이어져도 새 알림으로 다시 띄운다
    setNotice({ key: performance.now(), message, tone })
  const clear = useCallback(() => setNotice(null), [])

  useEffect(() => {
    addEventListener('popstate', clear)
    return () => removeEventListener('popstate', clear)
  }, [clear])

  const signOut = () => {
    setNotice(null)
    logout()
      .then(() => {
        // 로그인 화면으로 바뀌기 전에 주소만 옮기면 목록을 한 번 더 요청한다
        flushSync(() => onChange(null))
        navigate('/')
      })
      .catch((reason) => notify(errorMessage(reason), 'error'))
  }

  return (
    <div className="shell">
      <header className="bar">
        <Logo />
        <ProfileMenu
          member={member}
          triggerRef={trigger}
          onRename={() => {
            setNotice(null)
            setRenaming(true)
          }}
          onSignOut={signOut}
        />
      </header>
      {children(notify)}
      <div className="toaster" aria-live="polite">
        {notice && <Toast key={notice.key} message={notice.message} tone={notice.tone} onClose={clear} />}
      </div>
      {renaming && (
        <NicknameDialog
          current={member.nickname}
          returnFocus={trigger}
          onClose={() => setRenaming(false)}
          onSaved={(next) => {
            onChange(next)
            notify('닉네임을 바꿨습니다.')
            setRenaming(false)
          }}
        />
      )}
    </div>
  )
}
