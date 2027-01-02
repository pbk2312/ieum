import { toRoute } from './route'

const KEY = 'ieum-return-path'

const canReturnTo = (path: string) => ['gathering', 'meetup', 'invite'].includes(toRoute(path).name)

/** 네이버에서는 늘 같은 주소로 돌아오므로 떠나기 전에 보던 화면을 적어 둔다. */
export function rememberReturnPath(path: string) {
  if (toRoute(path).name === 'callback') return
  if (canReturnTo(path)) sessionStorage.setItem(KEY, path)
  else sessionStorage.removeItem(KEY)
}

export function takeReturnPath(): string {
  const path = sessionStorage.getItem(KEY)
  sessionStorage.removeItem(KEY)
  return path && canReturnTo(path) ? path : '/'
}
