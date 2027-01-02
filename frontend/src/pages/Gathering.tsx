import { useCallback, useState } from 'react'
import {
  changeGathering,
  deleteGathering,
  fetchGathering,
  leaveGathering,
  reissueInviteCode,
  removeParticipant,
} from '../api/gatherings'
import type { Member } from '../api/members'
import { isNotFound } from '../api/response'
import ConfirmDialog, { type Confirmation } from '../components/ConfirmDialog'
import GatheringDialog from '../components/GatheringDialog'
import GroupTile from '../components/GroupTile'
import Icon from '../components/Icon'
import InviteLink from '../components/InviteLink'
import Link from '../components/Link'
import MeetupSection from '../components/MeetupSection'
import Menu from '../components/Menu'
import { MissingGathering } from '../components/Missing'
import ParticipantSection from '../components/ParticipantSection'
import Pending from '../components/Pending'
import type { Notify } from '../components/Shell'
import { isOwnedBy } from '../gathering'
import { navigate } from '../route'
import { useLoad } from '../useLoad'

type Props = { id: number; member: Member; notify: Notify }

export default function Gathering({ id, member, notify }: Props) {
  const { data: gathering, setData, error, reload } = useLoad(useCallback(() => fetchGathering(id), [id]))
  const [editing, setEditing] = useState(false)
  const [confirming, setConfirming] = useState<Confirmation | null>(null)

  if (!gathering) {
    return isNotFound(error) ? (
      <MissingGathering />
    ) : (
      <main className="page" tabIndex={-1}>
        <Pending titled loading="모임을 불러오는 중입니다." error={error} onRetry={reload} />
      </main>
    )
  }

  const { name, description, inviteCode, participants, maxParticipants } = gathering
  const isOwner = isOwnedBy(gathering, member.id)

  const goHome = (message: string) => {
    navigate('/')
    notify(message)
  }

  const confirmDelete = () =>
    setConfirming({
      title: '모임을 삭제할까요?',
      message: '참여자 모두에게서 모임이 없어집니다. 되돌릴 수 없습니다.',
      action: '삭제',
      busyAction: '삭제하는 중',
      danger: true,
      run: async () => {
        await deleteGathering(id)
        goHome('모임을 삭제했습니다.')
      },
    })

  const confirmLeave = () =>
    setConfirming({
      title: '모임에서 나갈까요?',
      message: '다시 참여하려면 초대 링크가 필요합니다.',
      action: '나가기',
      busyAction: '나가는 중',
      danger: true,
      run: async () => {
        await leaveGathering(id)
        goHome('모임에서 나왔습니다.')
      },
    })

  const confirmReissue = () =>
    setConfirming({
      title: '초대 링크를 재발급할까요?',
      message: '이전 링크로는 더 이상 참여할 수 없습니다.',
      action: '재발급',
      busyAction: '재발급하는 중',
      run: async () => {
        const code = await reissueInviteCode(id)
        setData((current) => current && { ...current, inviteCode: code })
        notify('초대 링크를 재발급했습니다.')
      },
    })

  const confirmRemove = (memberId: number, nickname: string) =>
    setConfirming({
      title: '참여자를 내보낼까요?',
      message: `${nickname} 님을 내보냅니다. 초대 링크도 새로 바뀌어 이전 링크로는 참여할 수 없습니다.`,
      action: '내보내기',
      busyAction: '내보내는 중',
      danger: true,
      run: async () => {
        await removeParticipant(id, memberId)
        await reload()
        notify(`${nickname} 님을 내보냈습니다. 초대 링크도 바뀌었습니다.`)
      },
    })

  return (
    <main className="page" tabIndex={-1}>
      <Link className="back" href="/">
        <Icon name="left" size={18} />내 모임
      </Link>
      <div className="heading title">
        <GroupTile id={id} name={name} />
        <h1>{name}</h1>
        <Menu
          label="모임 관리"
          items={
            isOwner
              ? [
                  { label: '모임 수정', icon: 'pencil', run: () => setEditing(true) },
                  { label: '모임 삭제', icon: 'trash', danger: true, run: confirmDelete },
                ]
              : [{ label: '모임 나가기', icon: 'out', danger: true, run: confirmLeave }]
          }
        />
      </div>
      {description && <p className="description">{description}</p>}
      <div className="columns">
        <MeetupSection gatheringId={id} notify={notify} />
        <div className="side">
          <InviteLink code={inviteCode} notify={notify} onReissue={isOwner ? confirmReissue : undefined} />
          <ParticipantSection
            participants={participants}
            maxParticipants={maxParticipants}
            me={member}
            onRemove={isOwner ? confirmRemove : undefined}
          />
        </div>
      </div>
      {editing && (
        <GatheringDialog
          title="모임 수정"
          action="저장"
          initial={{ name, description: description ?? '' }}
          save={(details) => changeGathering(id, details)}
          onClose={() => setEditing(false)}
          onSaved={(changed) => {
            setData(changed)
            setEditing(false)
            notify('모임을 수정했습니다.')
          }}
        />
      )}
      {confirming && <ConfirmDialog {...confirming} onClose={() => setConfirming(null)} />}
    </main>
  )
}
