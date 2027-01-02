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
import { formatSlot, isPast, leaders, seoulToday, turnout, withPendingVotes } from '../schedule'
import type { useSchedule } from '../useSchedule'
import CandidateRow from './CandidateRow'
import ConfirmDialog, { type Confirmation } from './ConfirmDialog'
import ConfirmedSchedule from './ConfirmedSchedule'
import EmptyState from './EmptyState'
import Icon from './Icon'
import Pending from './Pending'
import ScheduleCandidateDialog from './ScheduleCandidateDialog'
import type { Notify } from './Shell'
import Turnout from './Turnout'

type Props = {
  gatheringId: number
  meetupId: number
  schedule: ReturnType<typeof useSchedule>
  member: Member
  isOwner: boolean
  participantIds: number[]
  notify: Notify
}

export default function ScheduleSection({
  gatheringId,
  meetupId,
  schedule,
  member,
  isOwner,
  participantIds,
  notify,
}: Props) {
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
      danger: true,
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

  const canPropose = data && !confirmed
  const { voted, waiting } = turnout(candidates, participantIds)
  const leading = leaders(candidates, today)

  const proposeButton = (style: 'primary' | 'secondary') => (
    <button type="button" className={`button ${style}`} onClick={() => setProposing(true)}>
      <Icon name="plus" size={18} />
      후보 올리기
    </button>
  )

  return (
    <div className={canPropose && candidates.length > 0 ? 'columns' : 'single'}>
      <section aria-labelledby="schedule-title">
        <div className="heading">
          <div>
            <h2 id="schedule-title">{confirmed ? '확정된 일정' : '일정 투표'}</h2>
            {canPropose && candidates.length > 0 && <p className="muted">되는 날을 모두 골라 주세요.</p>}
          </div>
          {canPropose && candidates.length > 0 && proposeButton('secondary')}
        </div>
        {!data ? (
          <Pending loading="일정을 불러오는 중입니다." error={error} onRetry={reload} />
        ) : confirmed ? (
          <ConfirmedSchedule
            candidate={confirmed}
            member={member}
            today={today}
            onCancel={isOwner ? askCancel : undefined}
          />
        ) : candidates.length === 0 ? (
          <EmptyState icon="calendar" title="아직 후보가 없어요." message="되는 날을 올리면 모두가 투표할 수 있어요.">
            {proposeButton('primary')}
          </EmptyState>
        ) : (
          <ul className="candidates">
            {candidates.map((candidate) => (
              <CandidateRow
                key={candidate.id}
                candidate={candidate}
                member={member}
                today={today}
                participantCount={participantIds.length}
                leading={leading.includes(candidate)}
                pending={pending.has(candidate.id)}
                onToggle={(next) => toggle(candidate.id, next)}
                onConfirm={isOwner && !isPast(candidate.date, today) ? () => askConfirm(candidate) : undefined}
                onRemove={isOwner || candidate.proposerId === member.id ? () => askRemove(candidate) : undefined}
              />
            ))}
          </ul>
        )}
      </section>
      {canPropose && candidates.length > 0 && <Turnout voted={voted} waiting={waiting} me={member} />}
      {proposing && (
        <ScheduleCandidateDialog
          marked={candidates.map(({ date }) => date)}
          save={(slot) => change(() => proposeCandidate(gatheringId, meetupId, slot))}
          onSaved={() => {
            setProposing(false)
            notify('후보 일정을 올렸습니다.')
          }}
          onClose={() => setProposing(false)}
        />
      )}
      {confirming && <ConfirmDialog {...confirming} onClose={() => setConfirming(null)} />}
    </div>
  )
}
