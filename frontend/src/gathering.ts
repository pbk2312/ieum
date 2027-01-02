import type { Gathering } from './api/gatherings'
import type { Meetup } from './api/meetups'
import type { Schedule } from './api/schedule'

export const isOwnedBy = ({ participants }: Pick<Gathering, 'participants'>, memberId: number): boolean =>
  participants.some((participant) => participant.owner && participant.memberId === memberId)

/** 확정된 약속은 서버가 삭제해 주지 않는다. */
export function meetupActions(
  { creatorId }: Pick<Meetup, 'creatorId'>,
  { isOwner, memberId }: { isOwner: boolean; memberId: number },
  schedule: Pick<Schedule, 'confirmedCandidateId'> | undefined,
) {
  const rename = isOwner || creatorId === memberId
  return { rename, remove: rename && schedule?.confirmedCandidateId === null }
}

/** 자주 틀리는 길이만 먼저 확인한다. 보이지 않는 문자는 서버가 검사한다. */
export function nameProblem(value: string, target: '모임' | '약속' = '모임'): string | null {
  const { length } = value.trim()
  return length < 2 || length > 30 ? `${target} 이름은 2~30자로 입력하세요.` : null
}

export const descriptionProblem = (value: string): string | null =>
  value.trim().length > 500 ? '설명은 500자 이하로 입력하세요.' : null
