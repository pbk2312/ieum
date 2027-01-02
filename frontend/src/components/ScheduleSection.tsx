import { useState } from 'react'
import type { Member } from '../api/members'
import { errorMessage } from '../api/response'
import {
  cancelConfirmation,
  changeVote,
  confirmSchedule,
  proposeCandidate,
  removeCandidate,
  type ScheduleCandidate,
} from '../api/schedule'
import { formatSlot, isPast, seoulToday, withPendingVotes } from '../schedule'
import type { useSchedule } from '../useSchedule'
import ConfirmDialog, { type Confirmation } from './ConfirmDialog'
import Pending from './Pending'
import ScheduleCandidateDialog from './ScheduleCandidateDialog'
import type { Notify } from './Shell'
import VoterNames from './VoterNames'

type Props = {
  gatheringId: number
  meetupId: number
  schedule: ReturnType<typeof useSchedule>
  member: Member
  isOwner: boolean
  notify: Notify
}

export default function ScheduleSection({ gatheringId, meetupId, schedule, member, isOwner, notify }: Props) {
  const { data, error, reload, pending, change, vote } = schedule
  const [proposing, setProposing] = useState(false)
  const [confirming, setConfirming] = useState<Confirmation | null>(null)
  const today = seoulToday()

  const candidates = withPendingVotes(data?.candidates ?? [], pending, member.id)
  const confirmed = candidates.find(({ id }) => id === data?.confirmedCandidateId)

  const toggle = (candidateId: number, voted: boolean) => {
    vote(candidateId, voted, () => changeVote(gatheringId, meetupId, candidateId, voted)).catch((reason) =>
      notify(errorMessage(reason), 'error'),
    )
  }

  const askConfirm = (candidate: ScheduleCandidate) =>
    setConfirming({
      title: '이 일정으로 확정할까요?',
      message: `${formatSlot(candidate, today)} 일정으로 정합니다. 확정을 취소할 때까지 후보와 투표를 바꿀 수 없습니다.`,
      action: '확정',
      busyAction: '확정하는 중',
      run: async () => {
        await change(() => confirmSchedule(gatheringId, meetupId, candidate.id))
        notify('일정을 확정했습니다.')
      },
    })

  const askRemove = (candidate: ScheduleCandidate) =>
    setConfirming({
      title: '후보를 삭제할까요?',
      message: `${formatSlot(candidate, today)} 후보와 여기에 투표한 표가 모두 지워집니다. 되돌릴 수 없습니다.`,
      action: '삭제',
      busyAction: '삭제하는 중',
      run: async () => {
        await change(() => removeCandidate(gatheringId, meetupId, candidate.id))
        notify('후보 일정을 삭제했습니다.')
      },
    })

  const askCancel = () =>
    setConfirming({
      title: '확정을 취소할까요?',
      message: '정한 일정이 취소되고 투표가 다시 열립니다. 지금까지의 표는 그대로 남습니다.',
      action: '확정 취소',
      busyAction: '취소하는 중',
      run: async () => {
        await change(() => cancelConfirmation(gatheringId, meetupId))
        notify('확정을 취소했습니다. 다시 투표할 수 있습니다.')
      },
    })

  return (
    <section aria-labelledby="schedule-title">
      <div className="heading">
        <h2 id="schedule-title">일정</h2>
        {data && (!confirmed || isOwner) && (
          <div className="actions">
            {confirmed ? (
              <button type="button" className="button quiet small" onClick={askCancel}>
                확정 취소
              </button>
            ) : (
              <button type="button" className="button quiet small" onClick={() => setProposing(true)}>
                후보 올리기
              </button>
            )}
          </div>
        )}
      </div>
      {!data ? (
        <Pending loading="일정을 불러오는 중입니다." error={error} onRetry={reload} />
      ) : confirmed ? (
        <>
          <p className="confirmed">
            {isPast(confirmed.date, today) ? (
              <>
                {formatSlot(confirmed, today)} <span className="muted">지난 날짜</span>
              </>
            ) : (
              `${formatSlot(confirmed, today)}에 만나요.`
            )}
          </p>
          <VoterNames voterIds={confirmed.voterIds} me={member} />
        </>
      ) : candidates.length === 0 ? (
        <p className="muted">아직 후보가 없어요. 되는 날을 올려 보세요.</p>
      ) : (
        <>
          <p className="muted">되는 날을 모두 골라 주세요.</p>
          <ul className="candidates">
            {candidates.map((candidate) => {
              const { id, proposerId, voterIds } = candidate
              const past = isPast(candidate.date, today)
              const slot = formatSlot(candidate, today)
              return (
                <li key={id} className="candidate">
                  <label>
                    <input
                      type="checkbox"
                      checked={voterIds.includes(member.id)}
                      aria-disabled={pending.has(id)}
                      onChange={(event) => toggle(id, event.target.checked)}
                    />
                    <span className="candidate-slot">{slot}</span>
                    <span className="muted">{voterIds.length}명</span>
                    {past && <span className="muted">지난 날짜</span>}
                  </label>
                  {(isOwner || proposerId === member.id) && (
                    <div className="candidate-actions">
                      {isOwner && !past && (
                        <button
                          type="button"
                          className="button quiet small"
                          aria-label={`${slot} 확정`}
                          onClick={() => askConfirm(candidate)}
                        >
                          확정
                        </button>
                      )}
                      <button
                        type="button"
                        className="button quiet small"
                        aria-label={`${slot} 삭제`}
                        onClick={() => askRemove(candidate)}
                      >
                        삭제
                      </button>
                    </div>
                  )}
                  <VoterNames voterIds={voterIds} me={member} />
                </li>
              )
            })}
          </ul>
        </>
      )}
      {proposing && (
        <ScheduleCandidateDialog
          save={(slot) => change(() => proposeCandidate(gatheringId, meetupId, slot))}
          onSaved={() => {
            setProposing(false)
            notify('후보 일정을 올렸습니다.')
          }}
          onClose={() => setProposing(false)}
        />
      )}
      {confirming && <ConfirmDialog {...confirming} onClose={() => setConfirming(null)} />}
    </section>
  )
}
