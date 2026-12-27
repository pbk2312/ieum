import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchMe, type Member } from './api/members'
import { errorMessage } from './api/response'
import { loginErrorMessage } from './loginError'
import Home from './pages/Home'
import Landing from './pages/Landing'
import { navigate, useRoute } from './route'

export default function App() {
  const route = useRoute()
  // undefined 는 확인 중, null 은 로그아웃 상태다
  const [member, setMember] = useState<Member | null>()
  const [error, setError] = useState('')
  const firstRoute = useRef(route)

  const check = useCallback(() => {
    fetchMe()
      .then(setMember)
      .catch((reason) => setError(errorMessage(reason)))
  }, [])

  useEffect(check, [check])

  const retry = () => {
    setError('')
    setMember(undefined)
    check()
  }

  useEffect(() => {
    if (member && route !== 'home') navigate('/', { replace: true })
  }, [member, route])

  useEffect(() => {
    if (firstRoute.current === route) return
    firstRoute.current = route
    document.querySelector('main')?.focus({ preventScroll: true })
  }, [route])

  const returning = route === 'callback'
  const code = returning ? new URLSearchParams(location.search).get('error') : null

  if (member) return <Home member={member} onChange={setMember} />
  if (member === undefined && !error) {
    return (
      <p className="checking" role="status">
        {returning && code === null ? '로그인하는 중입니다.' : '로그인 상태를 확인하는 중입니다.'}
      </p>
    )
  }
  return (
    <Landing
      failure={returning ? loginErrorMessage(code ?? 'login_failed') : null}
      error={error}
      onRetry={retry}
    />
  )
}
