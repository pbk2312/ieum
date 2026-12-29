import { useState } from 'react'
import { errorMessage } from '../api/response'
import Notice from './Notice'

type Props = { loading: string; error: unknown; onRetry: () => Promise<void> }

export default function Pending({ loading, error, onRetry }: Props) {
  const [retrying, setRetrying] = useState(false)

  if (error === undefined) {
    return (
      <p className="loading" role="status">
        {loading}
      </p>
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
      <button type="button" className="button primary" disabled={retrying} onClick={retry}>
        {retrying ? '불러오는 중' : '다시 시도'}
      </button>
    </div>
  )
}
