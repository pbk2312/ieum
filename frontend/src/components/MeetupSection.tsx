import { useCallback, useState } from 'react'
import { createMeetup, fetchMeetups, type Meetup } from '../api/meetups'
import { navigate } from '../route'
import { isPast, meetupStatus, seoulToday, untilText } from '../schedule'
import { useLoad } from '../useLoad'
import Badge from './Badge'
import DateTile from './DateTile'
import EmptyState from './EmptyState'
import Icon from './Icon'
import Link from './Link'
import MeetupDialog from './MeetupDialog'
import Pending from './Pending'
import type { Notify } from './Shell'

function MeetupRow({ meetup, href, today }: { meetup: Meetup; href: string; today: string }) {
  const { name, confirmed, candidateCount } = meetup
  const past = confirmed !== null && isPast(confirmed.date, today)
  return (
    <Link className="row-link" href={href}>
      <DateTile slot={confirmed} tone={past ? 'past' : 'confirmed'} />
      <span className="row-text">
        <span className="row-name">{name}</span>
        <span className="muted">
          {confirmed
            ? meetupStatus(meetup, today)
            : candidateCount > 0
              ? `후보 ${candidateCount}개`
              : '되는 날을 올려 주세요'}
        </span>
      </span>
      {confirmed ? (
        <Badge tone={past ? 'neutral' : 'confirmed'}>{past ? '지난 약속' : untilText(confirmed.date, today)}</Badge>
      ) : (
        <Badge tone={candidateCount > 0 ? 'voting' : 'neutral'}>{candidateCount > 0 ? '투표 중' : '후보 없음'}</Badge>
      )}
      <Icon name="right" size={18} />
    </Link>
  )
}

export default function MeetupSection({ gatheringId, notify }: { gatheringId: number; notify: Notify }) {
  const { data: meetups, error, reload } = useLoad(useCallback(() => fetchMeetups(gatheringId), [gatheringId]))
  const [creating, setCreating] = useState(false)
  const today = seoulToday()
  const pathOf = (id: number) => `/gatherings/${gatheringId}/meetups/${id}`

  const createButton = (
    <button type="button" className="button primary" onClick={() => setCreating(true)}>
      <Icon name="plus" size={18} />
      약속 만들기
    </button>
  )

  return (
    <section aria-labelledby="meetups-title">
      <div className="heading">
        <h2 id="meetups-title">약속</h2>
        {meetups && meetups.length > 0 && createButton}
      </div>
      {!meetups ? (
        <Pending loading="약속을 불러오는 중입니다." error={error} onRetry={reload} />
      ) : meetups.length === 0 ? (
        <EmptyState icon="calendar" title="아직 약속이 없어요." message="약속을 만들고 되는 날을 모아 보세요.">
          {createButton}
        </EmptyState>
      ) : (
        <ul className="rows">
          {meetups.map((meetup) => (
            <li key={meetup.id}>
              <MeetupRow meetup={meetup} href={pathOf(meetup.id)} today={today} />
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
