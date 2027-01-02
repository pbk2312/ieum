import { expect, test, vi } from 'vitest'
import { ApiError } from './api/response'
import type { Schedule } from './api/schedule'
import { createScheduleQueue } from './scheduleQueue'

const schedule = (confirmedCandidateId: number): Schedule => ({ confirmedCandidateId, candidates: [] })

const deferred = () => {
  let resolve!: (schedule: Schedule) => void
  const promise = new Promise<Schedule>((done) => {
    resolve = done
  })
  return { promise, resolve }
}

const setup = () => {
  const onSaved = vi.fn<(schedule: Schedule) => void>()
  const onPending = vi.fn<(pending: ReadonlyMap<number, boolean>) => void>()
  const reload = vi.fn(async () => {})
  return { onSaved, onPending, reload, queue: createScheduleQueue({ onSaved, onPending, reload }) }
}

const shown = (onPending: ReturnType<typeof setup>['onPending']) => [...(onPending.mock.lastCall?.[0] ?? [])]

test('앞 요청이 끝난 뒤에 다음 요청을 보낸다', async () => {
  const { queue, onSaved, onPending } = setup()
  const first = deferred()
  const sendSecond = vi.fn(async () => schedule(2))

  const voting = queue.vote(1, true, () => first.promise)
  const second = queue.vote(2, false, sendSecond)
  await Promise.resolve()

  expect(shown(onPending)).toEqual([[1, true], [2, false]])
  expect(sendSecond).not.toHaveBeenCalled()

  first.resolve(schedule(1))
  await Promise.all([voting, second])
  expect(onSaved.mock.calls).toEqual([[schedule(1)], [schedule(2)]])
  expect(shown(onPending)).toEqual([])
})

test('저장 중인 후보를 다시 누르면 무시한다', async () => {
  const { queue } = setup()
  const first = deferred()
  const again = vi.fn(async () => schedule(1))

  const voting = queue.vote(1, true, () => first.promise)
  await queue.vote(1, false, again)
  first.resolve(schedule(1))
  await voting

  expect(again).not.toHaveBeenCalled()
})

test('연결이 끊기면 표를 되돌리고 보던 일정을 남긴다', async () => {
  const { queue, onSaved, onPending, reload } = setup()

  const failed = queue.vote(1, true, async () => {
    throw new TypeError('연결 실패')
  })
  const next = queue.vote(2, true, async () => schedule(2))

  await expect(failed).rejects.toThrow('연결 실패')
  await next
  expect(reload).not.toHaveBeenCalled()
  expect(onSaved.mock.calls).toEqual([[schedule(2)]])
  expect(shown(onPending)).toEqual([])
})

test.each([403, 404, 409])('%i 면 일정을 다시 불러온 뒤 실패를 알린다', async (status) => {
  const { queue, reload } = setup()

  await expect(
    queue.change(async () => {
      throw new ApiError('거절', status)
    }),
  ).rejects.toThrow('거절')
  expect(reload).toHaveBeenCalledOnce()
})

test('약속 삭제처럼 일정을 돌려주지 않는 요청도 차례를 지킨다', async () => {
  const { queue } = setup()
  const first = deferred()
  const remove = vi.fn(async () => {})

  const voting = queue.vote(1, true, () => first.promise)
  const removing = queue.run(remove)
  await Promise.resolve()
  expect(remove).not.toHaveBeenCalled()

  first.resolve(schedule(1))
  await Promise.all([voting, removing])
  expect(remove).toHaveBeenCalledOnce()
})
