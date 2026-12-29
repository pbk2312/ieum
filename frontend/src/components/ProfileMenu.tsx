import { useRef, type Ref } from 'react'
import type { Member } from '../api/members'
import Avatar from './Avatar'

type Props = {
  member: Member
  triggerRef: Ref<HTMLButtonElement>
  onRename: () => void
  onSignOut: () => void
}

export default function ProfileMenu({ member, triggerRef, onRename, onSignOut }: Props) {
  const menu = useRef<HTMLDivElement>(null)

  const choose = (action: () => void) => () => {
    menu.current?.hidePopover()
    action()
  }

  return (
    <>
      <button ref={triggerRef} type="button" className="profile" popoverTarget="profile-menu">
        <Avatar member={member} />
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
