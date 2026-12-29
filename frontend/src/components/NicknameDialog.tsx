import { useState, type RefObject } from 'react'
import { changeNickname, type Member } from '../api/members'
import { errorMessage } from '../api/response'
import { nicknameProblem } from '../nickname'
import Dialog from './Dialog'

type Props = {
  current: string
  returnFocus: RefObject<HTMLButtonElement | null>
  onSaved: (member: Member) => void
  onClose: () => void
}

export default function NicknameDialog({ current, returnFocus, onSaved, onClose }: Props) {
  const [value, setValue] = useState(current)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const submit = async () => {
    const problem = nicknameProblem(value)
    setError(problem ?? '')
    if (problem) return
    setSaving(true)
    try {
      onSaved(await changeNickname(value.trim()))
    } catch (reason) {
      setError(errorMessage(reason))
      setSaving(false)
    }
  }

  return (
    <Dialog
      title="닉네임 변경"
      action="저장"
      busyAction="저장하는 중"
      busy={saving}
      disabled={value.trim() === current}
      returnFocus={returnFocus}
      onSubmit={submit}
      onClose={onClose}
    >
      <label htmlFor="nickname">새 닉네임</label>
      <input
        id="nickname"
        value={value}
        autoComplete="nickname"
        aria-invalid={error !== ''}
        aria-describedby="nickname-help"
        onChange={(event) => {
          setValue(event.target.value)
          setError('')
        }}
      />
      <p id="nickname-help" className={error ? 'help error' : 'help'} aria-live="polite">
        {error || '2~20자로 입력하세요.'}
      </p>
    </Dialog>
  )
}
