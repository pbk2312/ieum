import type { Ref } from 'react'
import type { Member } from '../api/members'
import Avatar from './Avatar'
import Icon from './Icon'
import Menu from './Menu'

type Props = {
  member: Member
  triggerRef: Ref<HTMLButtonElement>
  onRename: () => void
  onSignOut: () => void
}

export default function ProfileMenu({ member, triggerRef, onRename, onSignOut }: Props) {
  return (
    <Menu
      className="profile"
      triggerRef={triggerRef}
      items={[
        { label: '닉네임 변경', icon: 'pencil', run: onRename },
        { label: '로그아웃', icon: 'out', run: onSignOut },
      ]}
    >
      <Avatar member={member} />
      <span className="profile-name">{member.nickname}</span>
      <Icon name="down" size={16} />
    </Menu>
  )
}
