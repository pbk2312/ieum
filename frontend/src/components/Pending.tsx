import { useState } from 'react'
import { errorMessage } from '../api/response'
import Notice from './Notice'

type Props = {
  loading: string
  error: unknown
  onRetry: () => Promise<void>
  /** 제목까지 불러오는 화면이면 true 다. */
  titled?: boolean
}

export default function Pending({ loading, error, onRetry, titled = false }: Props) {
  const [retrying, setRetrying] = useState(false)

  if (error === undefined) {
    return (
      <div className="skeleton" role="status">
        <span className="visually-hidden">{loading}</span>
        {titled && <span className="skeleton-title" />}
        <span className="skeleton-row" />
        <span className="skeleton-row" />
        <span className="skeleton-row" />
      </div>
    )
  }

  const retry = async () => {
    setRetrying(true)
    await onRetry()
    setRetrying(false)
  }

  return (
    <div className="failed">
      <Notice message={errorMessage(error)} />
      <button type="button" className="button secondary" disabled={retrying} aria-busy={retrying} onClick={retry}>
        {retrying ? '불러오는 중' : '다시 시도'}
      </button>
    </div>
  )
}
