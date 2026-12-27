import { expect, test } from 'vitest'
import { toRoute } from './route'

test.each([
  ['/', 'home'],
  ['/login', 'home'],
  ['/login/callback/', 'callback'],
  ['/login/callback', 'callback'],
  ['/unknown', 'home'],
])('%s 는 %s 화면이다', (path, route) => {
  expect(toRoute(path)).toBe(route)
})
