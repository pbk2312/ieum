import { useState } from 'react'
import type { Member } from '../api/members'

const COLORS = 6

export default function Avatar({ member }: { member: Member }) {
  const [failedImage, setFailedImage] = useState<string | null>(null)

  return member.profileImage && member.profileImage !== failedImage ? (
    <img
      className="avatar"
      src={member.profileImage}
      alt=""
      width={36}
      height={36}
      referrerPolicy="no-referrer"
      onError={() => setFailedImage(member.profileImage)}
    />
  ) : (
    <span className={`avatar tone-${member.id % COLORS}`} aria-hidden="true">
      {Array.from(member.nickname)[0]}
    </span>
  )
}
