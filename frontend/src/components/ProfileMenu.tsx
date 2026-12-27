import { useRef, useState, type Ref } from 'react'
import type { Member } from '../api/members'

type Props = {
  member: Member
  triggerRef: Ref<HTMLButtonElement>
  onRename: () => void
  onSignOut: () => void
}

export default function ProfileMenu({ member, triggerRef, onRename, onSignOut }: Props) {
  const menu = useRef<HTMLDivElement>(null)
  const [imageFailed, setImageFailed] = useState(false)

  const choose = (action: () => void) => () => {
    menu.current?.hidePopover()
    action()
  }

  return (
    <>
      <button ref={triggerRef} type="button" className="profile" popoverTarget="profile-menu">
        {member.profileImage && !imageFailed ? (
          <img
            src={member.profileImage}
            alt=""
            width={36}
            height={36}
            referrerPolicy="no-referrer"
            onError={() => setImageFailed(true)}
          />
        ) : (
          <span className="initial" aria-hidden="true">
            {Array.from(member.nickname)[0]}
          </span>
        )}
        <span className="profile-name">{member.nickname}</span>
        <svg viewBox="0 0 12 12" width="12" height="12" aria-hidden="true">
          <path d="m2 4 4 4 4-4" fill="none" stroke="currentColor" strokeWidth="2" />
        </svg>
      </button>
      <div ref={menu} id="profile-menu" className="menu" popover="auto">
        <button type="button" onClick={choose(onRename)}>
          닉네임 변경
        </button>
        <button type="button" onClick={choose(onSignOut)}>
          로그아웃
        </button>
      </div>
    </>
  )
}
