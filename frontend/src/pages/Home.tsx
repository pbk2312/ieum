import { useState } from 'react'
import { createGathering, fetchMyGatherings } from '../api/gatherings'
import type { Member } from '../api/members'
import Badge from '../components/Badge'
import GatheringDialog from '../components/GatheringDialog'
import GroupTile from '../components/GroupTile'
import Icon from '../components/Icon'
import Link from '../components/Link'
import Pending from '../components/Pending'
import Photo from '../components/Photo'
import type { Notify } from '../components/Shell'
import { navigate } from '../route'
import { useLoad } from '../useLoad'

export default function Home({ member, notify }: { member: Member; notify: Notify }) {
  const { data: gatherings, error, reload } = useLoad(fetchMyGatherings)
  const [creating, setCreating] = useState(false)

  const createButton = (
    <button type="button" className="button primary" onClick={() => setCreating(true)}>
      <Icon name="plus" size={18} />
      모임 만들기
    </button>
  )

  return (
    <>
      {!gatherings ? (
        <main className="page" tabIndex={-1}>
          <h1>내 모임</h1>
          <Pending loading="모임을 불러오는 중입니다." error={error} onRetry={reload} />
        </main>
      ) : gatherings.length === 0 ? (
        <main className="split" tabIndex={-1}>
          <div className="split-text">
            <h1>첫 모임을 만들어 볼까요?</h1>
            <p className="lead">모임을 만들고 초대 링크를 보내면, 다 같이 되는 날을 투표로 정할 수 있어요.</p>
            {createButton}
          </div>
          <Photo name="window-seat" alt="" sizes="(min-width: 960px) 45vw, 100vw" />
        </main>
      ) : (
        <main className="page" tabIndex={-1}>
          <div className="heading title">
            <h1>내 모임</h1>
            {createButton}
          </div>
          <ul className="gatherings">
            {gatherings.map(({ id, name, description, ownerId, participantCount }) => (
              <li key={id}>
                <Link className="gathering" href={`/gatherings/${id}`}>
                  <GroupTile id={id} name={name} />
                  <span className="row-text">
                    <span className="row-name">{name}</span>
                    {description && <span className="gathering-description">{description}</span>}
                    <span className="gathering-meta">
                      <Icon name="people" size={18} />
                      {participantCount}명{ownerId === member.id && <Badge>모임장</Badge>}
                    </span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </main>
      )}
      {creating && (
        <GatheringDialog
          title="모임 만들기"
          action="만들기"
          save={createGathering}
          onClose={() => setCreating(false)}
          onSaved={({ id }) => {
            navigate(`/gatherings/${id}`)
            notify('모임을 만들었습니다. 초대 링크를 보내 보세요.')
          }}
        />
      )}
    </>
  )
}
