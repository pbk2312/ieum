import { useRef, useState } from 'react'
import { logout } from '../api/auth'
import type { Member } from '../api/members'
import { errorMessage } from '../api/response'
import Link from '../components/Link'
import NicknameDialog from '../components/NicknameDialog'
import Notice from '../components/Notice'
import Photo from '../components/Photo'
import ProfileMenu from '../components/ProfileMenu'

type Props = { member: Member; onChange: (member: Member | null) => void }

export default function Home({ member, onChange }: Props) {
  const trigger = useRef<HTMLButtonElement>(null)
  const [renaming, setRenaming] = useState(false)
  const [notice, setNotice] = useState<{ message: string; tone: 'error' | 'done' } | null>(null)

  const signOut = () => {
    setNotice(null)
    logout()
      .then(() => onChange(null))
      .catch((reason) => setNotice({ message: errorMessage(reason), tone: 'error' }))
  }

  return (
    <div className="home">
      <header className="bar">
        <Link className="logo" href="/">
          이음
        </Link>
        <ProfileMenu
          key={member.profileImage}
          member={member}
          triggerRef={trigger}
          onRename={() => {
            setNotice(null)
            setRenaming(true)
          }}
          onSignOut={signOut}
        />
      </header>
      {notice && <Notice {...notice} />}
      <main className="empty" tabIndex={-1}>
        <div>
          <h1>아직 모임이 없어요.</h1>
          <p>모임 만들기는 준비 중이에요. 열리면 이곳에서 함께 갈 곳을 고를 수 있어요.</p>
        </div>
        <Photo name="window-seat" alt="" sizes="(min-width: 960px) 45vw, 100vw" />
      </main>
      {renaming && (
        <NicknameDialog
          current={member.nickname}
          returnFocus={trigger}
          onClose={() => setRenaming(false)}
          onSaved={(next) => {
            onChange(next)
            setNotice({ message: '닉네임을 바꿨습니다.', tone: 'done' })
            setRenaming(false)
          }}
        />
      )}
    </div>
  )
}
