import { useEffect, useRef, useState, type FormEvent, type RefObject } from 'react'
import { changeNickname, type Member } from '../api/members'
import { errorMessage } from '../api/response'
import { nicknameProblem } from '../nickname'

type Props = {
  current: string
  returnFocus: RefObject<HTMLButtonElement | null>
  onSaved: (member: Member) => void
  onClose: () => void
}

export default function NicknameDialog({ current, returnFocus, onSaved, onClose }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [value, setValue] = useState(current)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    const element = dialog.current
    const opener = returnFocus.current
    element?.showModal()
    return () => {
      element?.close()
      // 대화상자가 떠 있는 동안에는 뒤쪽 요소가 초점을 받지 못한다
      opener?.focus()
    }
  }, [returnFocus])

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (saving) return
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
    <dialog
      ref={dialog}
      aria-labelledby="nickname-title"
      onCancel={(event) => {
        event.preventDefault()
        if (!saving) onClose()
      }}
    >
      <form onSubmit={submit} noValidate>
        <h2 id="nickname-title">닉네임 변경</h2>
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
        <div className="dialog-actions">
          <button type="button" className="button quiet" disabled={saving} onClick={onClose}>
            취소
          </button>
          <button type="submit" className="button primary" disabled={saving || value.trim() === current}>
            {saving ? '저장하는 중' : '저장'}
          </button>
        </div>
      </form>
    </dialog>
  )
}
