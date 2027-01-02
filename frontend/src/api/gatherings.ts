import { authFetch } from './auth'
import { expectOk, unwrap } from './response'

const PLANNING_API_BASE_URL = import.meta.env.VITE_PLANNING_API_BASE_URL ?? 'http://localhost:8082'

export type GatheringSummary = {
  id: number
  name: string
  description: string | null
  ownerId: number
  participantCount: number
}

export type Participant = { memberId: number; owner: boolean }

export type Gathering = {
  id: number
  name: string
  description: string | null
  inviteCode: string
  maxParticipants: number
  participants: Participant[]
}

export type Invite = {
  name: string
  participantCount: number
  maxParticipants: number
  joined: boolean
  /** 참여자가 아니면 null 이다. */
  gatheringId: number | null
}

/** 설명은 빈 문자열을 보내야 지워진다. null 은 그대로 두라는 뜻이다. */
export type GatheringDetails = { name: string; description: string }

/** planning-service 에 보낸다. */
export const request = (method: string, path: string, body?: object) =>
  authFetch(
    path,
    body ? { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) } : { method },
    PLANNING_API_BASE_URL,
  )

export const fetchMyGatherings = async () => unwrap<GatheringSummary[]>(await request('GET', '/api/gatherings'))

export const createGathering = async (details: GatheringDetails) =>
  unwrap<Gathering>(await request('POST', '/api/gatherings', details))

export const fetchGathering = async (id: number) => unwrap<Gathering>(await request('GET', `/api/gatherings/${id}`))

export const changeGathering = async (id: number, details: GatheringDetails) =>
  unwrap<Gathering>(await request('PATCH', `/api/gatherings/${id}`, details))

export const deleteGathering = async (id: number) => expectOk(await request('DELETE', `/api/gatherings/${id}`))

export const reissueInviteCode = async (id: number) =>
  (await unwrap<{ inviteCode: string }>(await request('POST', `/api/gatherings/${id}/invite-code`))).inviteCode

export const leaveGathering = async (id: number) =>
  expectOk(await request('DELETE', `/api/gatherings/${id}/participants/me`))

export const removeParticipant = async (id: number, memberId: number) =>
  expectOk(await request('DELETE', `/api/gatherings/${id}/participants/${memberId}`))

export const fetchInvite = async (code: string) => unwrap<Invite>(await request('GET', `/api/gathering-invites/${code}`))

export const joinGathering = async (code: string) =>
  unwrap<Gathering>(await request('POST', `/api/gathering-invites/${code}/join`))
