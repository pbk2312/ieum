import { request } from './gatherings'
import { unwrap } from './response'

/** 날짜와 시간은 한국 시간이다. 시간을 정하지 않았으면 null 이다. */
export type ScheduleSlot = { date: string; startTime: string | null }

export type ScheduleCandidate = ScheduleSlot & { id: number; proposerId: number; voterIds: number[] }

export type Schedule = { confirmedCandidateId: number | null; candidates: ScheduleCandidate[] }

const send = async (method: string, gatheringId: number, meetupId: number, path = '', body?: object) =>
  unwrap<Schedule>(await request(method, `/api/gatherings/${gatheringId}/meetups/${meetupId}/schedule${path}`, body))

export const fetchSchedule = (gatheringId: number, meetupId: number) => send('GET', gatheringId, meetupId)

export const proposeCandidate = (gatheringId: number, meetupId: number, slot: ScheduleSlot) =>
  send('POST', gatheringId, meetupId, '/candidates', slot)

export const removeCandidate = (gatheringId: number, meetupId: number, candidateId: number) =>
  send('DELETE', gatheringId, meetupId, `/candidates/${candidateId}`)

export const changeVote = (gatheringId: number, meetupId: number, candidateId: number, voted: boolean) =>
  send(voted ? 'PUT' : 'DELETE', gatheringId, meetupId, `/candidates/${candidateId}/votes/me`)

export const confirmSchedule = (gatheringId: number, meetupId: number, candidateId: number) =>
  send('PUT', gatheringId, meetupId, '/confirmation', { candidateId })

export const cancelConfirmation = (gatheringId: number, meetupId: number) =>
  send('DELETE', gatheringId, meetupId, '/confirmation')
