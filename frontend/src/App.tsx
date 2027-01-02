import { useCallback, useEffect, useRef, useState } from 'react'
import { onSessionExpired } from './api/auth'
import { fetchMe, type Member } from './api/members'
import { errorMessage } from './api/response'
import Logo from './components/Logo'
import Shell from './components/Shell'
import { loginErrorMessage } from './loginError'
import Gathering from './pages/Gathering'
import Home from './pages/Home'
import Invite from './pages/Invite'
import Landing from './pages/Landing'
import Meetup from './pages/Meetup'
import { takeReturnPath } from './returnPath'
import { navigate, toRoute, usePathname } from './route'

export default function App() {
  const pathname = usePathname()
  const route = toRoute(pathname)
  // undefined 는 확인 중, null 은 로그아웃 상태다
  const [member, setMember] = useState<Member | null>()
  const [error, setError] = useState('')
  const firstPathname = useRef(pathname)

  const check = useCallback(() => {
    fetchMe()
      .then(setMember)
      .catch((reason) => setError(errorMessage(reason)))
  }, [])

  useEffect(check, [check])

  useEffect(() => onSessionExpired(() => setMember(null)), [])

  const retry = () => {
    setError('')
    setMember(undefined)
    check()
  }

  const returning = route.name === 'callback'
  const loggedIn = Boolean(member)

  useEffect(() => {
    if (loggedIn && returning) navigate(takeReturnPath(), { replace: true })
  }, [loggedIn, returning])

  useEffect(() => {
    if (firstPathname.current === pathname) return
    firstPathname.current = pathname
    document.querySelector('main')?.focus({ preventScroll: true })
  }, [pathname])

  const code = returning ? new URLSearchParams(location.search).get('error') : null

  if (member && !returning) {
    return (
      <Shell member={member} onChange={setMember}>
        {(notify) =>
          route.name === 'gathering' ? (
            <Gathering key={route.id} id={route.id} member={member} notify={notify} />
          ) : route.name === 'meetup' ? (
            <Meetup
              key={`${route.gatheringId}/${route.id}`}
              gatheringId={route.gatheringId}
              id={route.id}
              member={member}
              notify={notify}
            />
          ) : route.name === 'invite' ? (
            <Invite key={route.code} code={route.code} notify={notify} />
          ) : (
            <Home member={member} notify={notify} />
          )
        }
      </Shell>
    )
  }
  if (member || (member === undefined && !error)) {
    return (
      <div className="checking" role="status">
        <Logo />
        <p>{returning && code === null ? '로그인하는 중입니다.' : '로그인 상태를 확인하는 중입니다.'}</p>
      </div>
    )
  }
  return (
    <Landing
      failure={returning ? loginErrorMessage(code ?? 'login_failed') : null}
      invited={route.name === 'invite'}
      error={error}
      onRetry={retry}
    />
  )
}
