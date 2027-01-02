import { useState } from 'react'
import { createGathering, fetchMyGatherings } from '../api/gatherings'
import GatheringDialog from '../components/GatheringDialog'
import Link from '../components/Link'
import Pending from '../components/Pending'
import Photo from '../components/Photo'
import type { Notify } from '../components/Shell'
import { navigate } from '../route'
import { useLoad } from '../useLoad'

export default function Home({ notify }: { notify: Notify }) {
  const { data: gatherings, error, reload } = useLoad(fetchMyGatherings)
  const [creating, setCreating] = useState(false)

  const createButton = (
    <button type="button" className="button primary" onClick={() => setCreating(true)}>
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
        <main className="empty" tabIndex={-1}>
          <div>
            <h1>아직 모임이 없어요.</h1>
            <p>모임을 만들고 초대 링크로 함께할 사람을 불러 보세요.</p>
            {createButton}
          </div>
          <Photo name="window-seat" alt="" sizes="(min-width: 960px) 45vw, 100vw" />
        </main>
      ) : (
        <main className="page" tabIndex={-1}>
          <div className="heading">
            <h1>내 모임</h1>
            {createButton}
          </div>
          <ul className="rows">
            {gatherings.map(({ id, name, description, participantCount }) => (
              <li key={id}>
                <Link className="gathering-row" href={`/gatherings/${id}`}>
                  <span className="row-name">{name}</span>
                  <span className="row-count">{participantCount}명</span>
                  {description && <span className="row-description">{description}</span>}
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
