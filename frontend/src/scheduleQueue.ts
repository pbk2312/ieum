import { ApiError } from './api/response'
import type { Schedule } from './api/schedule'

type Events = {
  onSaved: (schedule: Schedule) => void
  /** 저장 중인 내 표다. 키는 후보 ID 다. */
  onPending: (pending: ReadonlyMap<number, boolean>) => void
  reload: () => Promise<void>
}

const isOutdated = (reason: unknown) => reason instanceof ApiError && [403, 404, 409].includes(reason.status)

/** 응답이 일정 전체라서 늦게 온 옛 응답이 새 상태를 덮지 않도록 한 번에 하나씩 보낸다. */
export function createScheduleQueue({ onSaved, onPending, reload }: Events) {
  const pending = new Map<number, boolean>()
  let last: Promise<unknown> = Promise.resolve()

  const run = <T>(send: () => Promise<T>): Promise<T> => {
    const result = last.then(async () => {
      try {
        return await send()
      } catch (reason) {
        if (isOutdated(reason)) await reload()
        throw reason
      }
    })
    last = result.catch(() => {})
    return result
  }

  const change = (send: () => Promise<Schedule>): Promise<void> => run(async () => onSaved(await send()))

  const vote = async (candidateId: number, voted: boolean, send: () => Promise<Schedule>): Promise<void> => {
    if (pending.has(candidateId)) return
    pending.set(candidateId, voted)
    onPending(new Map(pending))
    try {
      await change(send)
    } finally {
      pending.delete(candidateId)
      onPending(new Map(pending))
    }
  }

  return { run, change, vote }
}
