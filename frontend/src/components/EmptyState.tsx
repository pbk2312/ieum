import type { ReactNode } from 'react'
import Icon, { type IconName } from './Icon'

type Props = { icon: IconName; title: string; message: string; children?: ReactNode }

export default function EmptyState({ icon, title, message, children }: Props) {
  return (
    <div className="empty">
      <Icon name={icon} size={28} />
      <p className="empty-title">{title}</p>
      <p>{message}</p>
      {children}
    </div>
  )
}
