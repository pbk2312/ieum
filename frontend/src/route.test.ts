import { expect, test } from 'vitest'
import { toRoute } from './route'

const CODE = 'AbCdEfGhIjKlMnOpQr_-12'

test.each([
  ['/', { name: 'home' }],
  ['/login', { name: 'home' }],
  ['/login/callback/', { name: 'callback' }],
  ['/login/callback', { name: 'callback' }],
  ['/gatherings/12', { name: 'gathering', id: 12 }],
  ['/gatherings/12/', { name: 'gathering', id: 12 }],
  ['/gatherings/12/meetups/7', { name: 'meetup', gatheringId: 12, id: 7 }],
  ['/gatherings/12/meetups/7/', { name: 'meetup', gatheringId: 12, id: 7 }],
  ['/gatherings/12/meetups', { name: 'home' }],
  ['/gatherings/12/meetups/abc', { name: 'home' }],
  [`/invite/${CODE}`, { name: 'invite', code: CODE }],
  ['/gatherings', { name: 'home' }],
  ['/gatherings/abc', { name: 'home' }],
  ['/gatherings/12/edit', { name: 'home' }],
  ['/invite/short', { name: 'home' }],
  [`/invite/${CODE}x`, { name: 'home' }],
  ['/invite/..%2F..%2Fapi%2Fmembers', { name: 'home' }],
  ['/unknown', { name: 'home' }],
])('%s 의 화면', (path, route) => {
  expect(toRoute(path)).toEqual(route)
})
