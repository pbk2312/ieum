import { useState } from 'react'
import type { Gathering, GatheringDetails } from '../api/gatherings'
import { errorMessage } from '../api/response'
import { descriptionProblem, nameProblem } from '../gathering'
import Dialog from './Dialog'

type Props = {
  title: string
  action: string
  initial?: GatheringDetails
  save: (details: GatheringDetails) => Promise<Gathering>
  onSaved: (gathering: Gathering) => void
  onClose: () => void
}

export default function GatheringDialog({
  title,
  action,
  initial = { name: '', description: '' },
  save,
  onSaved,
  onClose,
}: Props) {
  const [name, setName] = useState(initial.name)
  const [description, setDescription] = useState(initial.description)
  const [checked, setChecked] = useState(false)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const nameError = checked ? nameProblem(name) : null
  const descriptionError = checked ? descriptionProblem(description) : null

  const submit = async () => {
    setChecked(true)
    setError('')
    if (nameProblem(name) || descriptionProblem(description)) return
    setSaving(true)
    try {
      onSaved(await save({ name: name.trim(), description: description.trim() }))
    } catch (reason) {
      setError(errorMessage(reason))
      setSaving(false)
    }
  }

  return (
    <Dialog
      title={title}
      action={action}
      busyAction="저장하는 중"
      busy={saving}
      disabled={name.trim() === initial.name && description.trim() === initial.description}
      onSubmit={submit}
      onClose={onClose}
    >
      <label htmlFor="gathering-name">이름</label>
      <input
        id="gathering-name"
        value={name}
        placeholder="예: 주말 등산 모임"
        autoComplete="off"
        aria-invalid={nameError !== null}
        aria-describedby="gathering-name-help"
        onChange={(event) => setName(event.target.value)}
      />
      <p id="gathering-name-help" className={nameError ? 'help error' : 'help'} aria-live="polite">
        {nameError ?? '2~30자로 입력하세요.'}
      </p>
      <label htmlFor="gathering-description">설명 (선택)</label>
      <textarea
        id="gathering-description"
        rows={4}
        value={description}
        aria-invalid={descriptionError !== null}
        aria-describedby="gathering-description-help"
        onChange={(event) => setDescription(event.target.value)}
      />
      <p id="gathering-description-help" className={descriptionError ? 'help error' : 'help'} aria-live="polite">
        {descriptionError ?? '500자까지 쓸 수 있습니다.'}
      </p>
      {error && (
        <p className="help error" role="alert">
          {error}
        </p>
      )}
    </Dialog>
  )
}
