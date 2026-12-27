import { useSyncExternalStore } from 'react'

export type Route = 'home' | 'callback'

export function toRoute(pathname: string): Route {
  return pathname.replace(/\/+$/, '') === '/login/callback' ? 'callback' : 'home'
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

export const useRoute = (): Route => toRoute(useSyncExternalStore(subscribe, () => location.pathname))
