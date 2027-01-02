import { request } from './gatherings'
import { unwrap } from './response'

/** 날짜와 시간은 한국 시간이다. 시간을 정하지 않았으면 null 이다. */
export type ScheduleSlot = { date: string; startTime: string | null }

export type ScheduleCandidate = ScheduleSlot & { id: number; proposerId: number; voterIds: number[] }

export type Schedule = { confirmedCandidateId: number | null; candidates: ScheduleCandidate[] }

const send = async (method: string, gatheringId: number, path = '', body?: object) =>
  unwrap<Schedule>(await request(method, `/api/gatherings/${gatheringId}/schedule${path}`, body))

export const fetchSchedule = (gatheringId: number) => send('GET', gatheringId)

export const proposeCandidate = (gatheringId: number, slot: ScheduleSlot) =>
  send('POST', gatheringId, '/candidates', slot)

export const removeCandidate = (gatheringId: number, candidateId: number) =>
  send('DELETE', gatheringId, `/candidates/${candidateId}`)

export const changeVote = (gatheringId: number, candidateId: number, voted: boolean) =>
  send(voted ? 'PUT' : 'DELETE', gatheringId, `/candidates/${candidateId}/votes/me`)

export const confirmSchedule = (gatheringId: number, candidateId: number) =>
  send('PUT', gatheringId, '/confirmation', { candidateId })

export const cancelConfirmation = (gatheringId: number) => send('DELETE', gatheringId, '/confirmation')
