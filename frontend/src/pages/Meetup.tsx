import { useCallback, useState } from 'react'
import { fetchGathering } from '../api/gatherings'
import { deleteMeetup, fetchMeetups, renameMeetup } from '../api/meetups'
import type { Member } from '../api/members'
import { ApiError, isNotFound } from '../api/response'
import ConfirmDialog from '../components/ConfirmDialog'
import Link from '../components/Link'
import MeetupDialog from '../components/MeetupDialog'
import Missing, { MissingGathering } from '../components/Missing'
import Pending from '../components/Pending'
import ScheduleSection from '../components/ScheduleSection'
import type { Notify } from '../components/Shell'
import { isOwnedBy } from '../gathering'
import { navigate } from '../route'
import { useLoad } from '../useLoad'
import { useSchedule } from '../useSchedule'

type Props = { gatheringId: number; id: number; member: Member; notify: Notify }

/** 약속 하나만 조회하는 API 가 없어 목록에서 찾는다. */
async function fetchPage(gatheringId: number, id: number) {
  const [gathering, meetups] = await Promise.all([fetchGathering(gatheringId), fetchMeetups(gatheringId)])
  return { gathering, meetup: meetups.find((meetup) => meetup.id === id) }
}

export default function Meetup({ gatheringId, id, member, notify }: Props) {
  const { data, setData, error, reload } = useLoad(useCallback(() => fetchPage(gatheringId, id), [gatheringId, id]))
  const schedule = useSchedule(gatheringId, id)
  const [renaming, setRenaming] = useState(false)
  const [deleting, setDeleting] = useState(false)

  if (!data) {
    return isNotFound(error) ? (
      <MissingGathering />
    ) : (
      <main className="page" tabIndex={-1}>
        <Pending loading="약속을 불러오는 중입니다." error={error} onRetry={reload} />
      </main>
    )
  }

  const { gathering, meetup } = data
  const gatheringPath = `/gatherings/${gatheringId}`

  if (!meetup || isNotFound(schedule.error)) {
    return (
      <Missing
        title="약속을 찾을 수 없습니다."
        message="약속이 삭제됐거나 주소가 잘못됐습니다."
        href={gatheringPath}
        action="모임으로"
      />
    )
  }

  const isOwner = isOwnedBy(gathering, member.id)
  const canEdit = isOwner || meetup.creatorId === member.id
  const canDelete = canEdit && schedule.data?.confirmedCandidateId === null

  const remove = async () => {
    try {
      await deleteMeetup(gatheringId, id)
    } catch (reason) {
      // 그사이 다른 사람이 확정했거나 삭제했을 수 있다
      if (reason instanceof ApiError) await schedule.reload()
      throw reason
    }
    navigate(gatheringPath)
    notify('약속을 삭제했습니다.')
  }

  return (
    <main className="page" tabIndex={-1}>
      <Link className="back" href={gatheringPath}>
        <span aria-hidden="true">←</span> {gathering.name}
      </Link>
      <div className="heading">
        <h1>{meetup.name}</h1>
        {canEdit && (
          <div className="actions">
            <button type="button" className="button quiet small" onClick={() => setRenaming(true)}>
              이름 변경
            </button>
            {canDelete && (
              <button type="button" className="button quiet small" onClick={() => setDeleting(true)}>
                삭제
              </button>
            )}
          </div>
        )}
      </div>
      <ScheduleSection
        gatheringId={gatheringId}
        meetupId={id}
        schedule={schedule}
        member={member}
        isOwner={isOwner}
        notify={notify}
      />
      {renaming && (
        <MeetupDialog
          title="약속 이름 변경"
          action="저장"
          initial={meetup.name}
          save={(name) => renameMeetup(gatheringId, id, name)}
          onClose={() => setRenaming(false)}
          onSaved={(renamed) => {
            setData({ gathering, meetup: renamed })
            setRenaming(false)
            notify('약속 이름을 바꿨습니다.')
          }}
        />
      )}
      {deleting && (
        <ConfirmDialog
          title="약속을 삭제할까요?"
          message="후보 일정과 표도 모두 지워집니다. 되돌릴 수 없습니다."
          action="삭제"
          busyAction="삭제하는 중"
          run={remove}
          onClose={() => setDeleting(false)}
        />
      )}
    </main>
  )
}
