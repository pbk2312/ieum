import type { Member } from '../api/members'
import AvatarStack from './AvatarStack'
import Badge from './Badge'
import DateTile from './DateTile'

const people = (...names: string[]): Member[] => names.map((nickname, id) => ({ id, nickname, profileImage: null }))

const SAMPLES = [
  { slot: { date: '2027-01-09', startTime: null }, text: '오후 2:00', members: people('서연', '도윤', '하린', '민재') },
  { slot: { date: '2027-01-10', startTime: null }, text: '오전 11:30', members: people('서연', '도윤') },
]

/** 로그인 전에 투표가 어떤 모습인지 보여 주는 예시다. 실제 모임이 아니다. */
export default function VoteSample() {
  return (
    <figure className="vote-sample">
      <figcaption>예시 · 주말 산책 일정 투표</figcaption>
      {SAMPLES.map(({ slot, text, members }, index) => (
        <div key={slot.date} className="vote-sample-row">
          <DateTile slot={slot} />
          <span className="row-text">
            <span>{text}</span>
            <AvatarStack members={members} />
          </span>
          {index === 0 && <Badge tone="lead">가장 많아요</Badge>}
          <span className="candidate-count">{members.length}명</span>
        </div>
      ))}
    </figure>
  )
}
