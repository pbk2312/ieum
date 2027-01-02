import { useCallback, useMemo, useState } from 'react'
import { fetchSchedule } from './api/schedule'
import { createScheduleQueue } from './scheduleQueue'
import { useLoad } from './useLoad'

export function useSchedule(gatheringId: number, meetupId: number) {
  const { data, setData, error, reload } = useLoad(
    useCallback(() => fetchSchedule(gatheringId, meetupId), [gatheringId, meetupId]),
  )
  const [pending, setPending] = useState<ReadonlyMap<number, boolean>>(new Map())
  const queue = useMemo(
    () => createScheduleQueue({ onSaved: setData, onPending: setPending, reload }),
    [setData, reload],
  )
  return { data, error, reload, pending, ...queue }
}
