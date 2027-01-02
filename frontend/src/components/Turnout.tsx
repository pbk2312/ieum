import type { Member } from '../api/members'
import { useMembers } from '../useMembers'
import Avatar from './Avatar'

type Props = { voted: number[]; waiting: number[]; me: Member }

export default function Turnout({ voted, waiting, me }: Props) {
  const members = useMembers(waiting, me)
  const total = voted.length + waiting.length

  return (
    <section className="turnout" aria-labelledby="turnout-title">
      <h2 id="turnout-title">투표 현황</h2>
      <p>
        {total}명 중 <strong>{voted.length}명</strong>이 골랐어요.
      </p>
      {waiting.length === 0 ? (
        <p className="muted">모두 골랐어요. 모임장이 일정을 확정하면 돼요.</p>
      ) : (
        <>
          <h3>아직 고르지 않았어요</h3>
          <ul className="participants">
            {waiting.map((id) => {
              const member = members.get(id)
              return (
                <li key={id} className="participant">
                  {member ? <Avatar member={member} /> : <span className="avatar" />}
                  <span className="participant-name">
                    {member?.nickname ?? '불러오는 중'}
                    {id === me.id && <span className="muted"> (나)</span>}
                  </span>
                </li>
              )
            })}
          </ul>
        </>
      )}
    </section>
  )
}
