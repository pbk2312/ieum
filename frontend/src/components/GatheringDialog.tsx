import { useState } from 'react'
import type { Gathering, GatheringDetails } from '../api/gatherings'
import { errorMessage } from '../api/response'
import { descriptionProblem, nameProblem } from '../gathering'
import Dialog from './Dialog'
import Field from './Field'
import Notice from './Notice'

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
      <Field id="gathering-name" label="이름" help="2~30자로 입력하세요." error={nameError}>
        {(control) => (
          <input
            {...control}
            value={name}
            placeholder="예: 주말 등산 모임"
            autoComplete="off"
            onChange={(event) => setName(event.target.value)}
          />
        )}
      </Field>
      <Field id="gathering-description" label="설명" optional help="500자까지 쓸 수 있습니다." error={descriptionError}>
        {(control) => (
          <textarea
            {...control}
            rows={4}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
        )}
      </Field>
      {error && <Notice message={error} />}
    </Dialog>
  )
}
