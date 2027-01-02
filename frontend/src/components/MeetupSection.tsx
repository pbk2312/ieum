import { useCallback, useState } from 'react'
import { createMeetup, fetchMeetups } from '../api/meetups'
import { navigate } from '../route'
import { meetupStatus, seoulToday } from '../schedule'
import { useLoad } from '../useLoad'
import Link from './Link'
import MeetupDialog from './MeetupDialog'
import Pending from './Pending'
import type { Notify } from './Shell'

export default function MeetupSection({ gatheringId, notify }: { gatheringId: number; notify: Notify }) {
  const { data: meetups, error, reload } = useLoad(useCallback(() => fetchMeetups(gatheringId), [gatheringId]))
  const [creating, setCreating] = useState(false)
  const today = seoulToday()
  const pathOf = (id: number) => `/gatherings/${gatheringId}/meetups/${id}`

  return (
    <section aria-labelledby="meetups-title">
      <div className="heading">
        <h2 id="meetups-title">약속</h2>
        {meetups && (
          <div className="actions">
            <button type="button" className="button quiet small" onClick={() => setCreating(true)}>
              약속 만들기
            </button>
          </div>
        )}
      </div>
      {!meetups ? (
        <Pending loading="약속을 불러오는 중입니다." error={error} onRetry={reload} />
      ) : meetups.length === 0 ? (
        <p className="muted">아직 약속이 없어요. 약속을 만들고 되는 날을 모아 보세요.</p>
      ) : (
        <ul className="rows">
          {meetups.map((meetup) => (
            <li key={meetup.id}>
              <Link className="row-link" href={pathOf(meetup.id)}>
                <span className="row-name">{meetup.name}</span>
                <span className="row-status">{meetupStatus(meetup, today)}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      {creating && (
        <MeetupDialog
          title="약속 만들기"
          action="만들기"
          save={(name) => createMeetup(gatheringId, name)}
          onClose={() => setCreating(false)}
          onSaved={({ id }) => {
            navigate(pathOf(id))
            notify('약속을 만들었습니다. 되는 날을 올려 보세요.')
          }}
        />
      )}
    </section>
  )
}
