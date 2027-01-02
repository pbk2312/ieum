import type { Gathering } from './api/gatherings'

export const isOwnedBy = ({ participants }: Gathering, memberId: number): boolean =>
  participants.some((participant) => participant.owner && participant.memberId === memberId)

/** 자주 틀리는 길이만 먼저 확인한다. 보이지 않는 문자는 서버가 검사한다. */
export function nameProblem(value: string, target: '모임' | '약속' = '모임'): string | null {
  const { length } = value.trim()
  return length < 2 || length > 30 ? `${target} 이름은 2~30자로 입력하세요.` : null
}

export const descriptionProblem = (value: string): string | null =>
  value.trim().length > 500 ? '설명은 500자 이하로 입력하세요.' : null
