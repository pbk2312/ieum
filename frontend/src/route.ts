import { useSyncExternalStore } from 'react'

export type Route =
  | { name: 'home' }
  | { name: 'callback' }
  | { name: 'gathering'; id: number }
  | { name: 'meetup'; gatheringId: number; id: number }
  | { name: 'invite'; code: string }

export function toRoute(pathname: string): Route {
  const path = pathname.replace(/\/+$/, '')
  if (path === '/login/callback') return { name: 'callback' }
  const gathering = /^\/gatherings\/(\d{1,15})$/.exec(path)
  if (gathering) return { name: 'gathering', id: Number(gathering[1]) }
  const meetup = /^\/gatherings\/(\d{1,15})\/meetups\/(\d{1,15})$/.exec(path)
  if (meetup) return { name: 'meetup', gatheringId: Number(meetup[1]), id: Number(meetup[2]) }
  const invite = /^\/invite\/([\w-]{22})$/.exec(path)
  if (invite) return { name: 'invite', code: invite[1] }
  return { name: 'home' }
}

// pushState 는 popstate 를 일으키지 않아 직접 알린다
export function navigate(path: string, { replace = false } = {}) {
  history[replace ? 'replaceState' : 'pushState'](null, '', path)
  dispatchEvent(new PopStateEvent('popstate'))
  scrollTo(0, 0)
}

const subscribe = (notify: () => void) => {
  addEventListener('popstate', notify)
  return () => removeEventListener('popstate', notify)
}

export const usePathname = (): string => useSyncExternalStore(subscribe, () => location.pathname)
