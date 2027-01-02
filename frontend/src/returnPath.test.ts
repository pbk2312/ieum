import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { rememberReturnPath, takeReturnPath } from './returnPath'

const INVITE = '/invite/AbCdEfGhIjKlMnOpQr_-12'
const stored = new Map<string, string>()

beforeEach(() => {
  stored.clear()
  vi.stubGlobal('sessionStorage', {
    getItem: (key: string) => stored.get(key) ?? null,
    setItem: (key: string, value: string) => stored.set(key, value),
    removeItem: (key: string) => stored.delete(key),
  })
})

afterEach(() => vi.unstubAllGlobals())

test.each([INVITE, '/gatherings/12', '/gatherings/12/meetups/7'])('%s 에서 로그인하면 한 번만 그 화면으로 돌아온다', (path) => {
  rememberReturnPath(path)

  expect(takeReturnPath()).toBe(path)
  expect(takeReturnPath()).toBe('/')
})

test('로그인에 실패하고 다시 시도해도 처음 보던 화면을 잊지 않는다', () => {
  rememberReturnPath(INVITE)
  rememberReturnPath('/login/callback')

  expect(takeReturnPath()).toBe(INVITE)
})

test('시작 페이지에서 로그인하면 전에 보던 화면을 잊는다', () => {
  rememberReturnPath(INVITE)
  rememberReturnPath('/')

  expect(takeReturnPath()).toBe('/')
})

test.each(['//evil.example/invite', 'https://evil.example', '/unknown'])(
  '저장된 값이 %s 여도 따라가지 않는다',
  (path) => {
    rememberReturnPath(INVITE)
    for (const key of stored.keys()) stored.set(key, path)

    expect(takeReturnPath()).toBe('/')
  },
)
