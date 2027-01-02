import { useState } from 'react'
import type { Meetup } from '../api/meetups'
import { errorMessage } from '../api/response'
import { nameProblem } from '../gathering'
import Dialog from './Dialog'
import Field from './Field'
import Notice from './Notice'

type Props = {
  title: string
  action: string
  initial?: string
  save: (name: string) => Promise<Meetup>
  onSaved: (meetup: Meetup) => void
  onClose: () => void
}

export default function MeetupDialog({ title, action, initial = '', save, onSaved, onClose }: Props) {
  const [name, setName] = useState(initial)
  const [checked, setChecked] = useState(false)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const nameError = checked ? nameProblem(name, '약속') : null

  const submit = async () => {
    setChecked(true)
    setError('')
    if (nameProblem(name, '약속')) return
    setSaving(true)
    try {
      onSaved(await save(name.trim()))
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
      disabled={name.trim() === initial}
      onSubmit={submit}
      onClose={onClose}
    >
      <Field id="meetup-name" label="이름" help="2~30자로 입력하세요." error={nameError}>
        {(control) => (
          <input
            {...control}
            value={name}
            placeholder="예: 1월 정기 산행"
            autoComplete="off"
            onChange={(event) => setName(event.target.value)}
          />
        )}
      </Field>
      {error && <Notice message={error} />}
    </Dialog>
  )
}
