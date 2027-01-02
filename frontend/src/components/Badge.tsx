import type { ReactNode } from 'react'

type Props = { tone?: 'neutral' | 'voting' | 'confirmed' | 'lead' | 'warning'; children: ReactNode }

export default function Badge({ tone = 'neutral', children }: Props) {
  return <span className={`badge badge-${tone}`}>{children}</span>
}
