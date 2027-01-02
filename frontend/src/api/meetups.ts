import { request } from './gatherings'
import { expectOk, unwrap } from './response'
import type { ScheduleSlot } from './schedule'

export type Meetup = {
  id: number
  name: string
  creatorId: number
  /** 일정을 확정하지 않았으면 null 이다. */
  confirmed: ScheduleSlot | null
  candidateCount: number
}

const base = (gatheringId: number) => `/api/gatherings/${gatheringId}/meetups`

export const fetchMeetups = async (gatheringId: number) => unwrap<Meetup[]>(await request('GET', base(gatheringId)))

export const createMeetup = async (gatheringId: number, name: string) =>
  unwrap<Meetup>(await request('POST', base(gatheringId), { name }))

export const renameMeetup = async (gatheringId: number, id: number, name: string) =>
  unwrap<Meetup>(await request('PATCH', `${base(gatheringId)}/${id}`, { name }))

export const deleteMeetup = async (gatheringId: number, id: number) =>
  expectOk(await request('DELETE', `${base(gatheringId)}/${id}`))
