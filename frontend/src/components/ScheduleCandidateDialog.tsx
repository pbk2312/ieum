import { useRef, useState } from 'react'
import { errorMessage } from '../api/response'
import type { ScheduleSlot } from '../api/schedule'
import { dateProblem, formatDate, lastDate, seoulToday } from '../schedule'
import Calendar from './Calendar'
import Dialog from './Dialog'
import Field from './Field'
import Notice from './Notice'

type Props = {
  /** 이미 후보로 올라온 날짜다. */
  marked: string[]
  save: (slot: ScheduleSlot) => Promise<void>
  onSaved: () => void
  onClose: () => void
}

export default function ScheduleCandidateDialog({ marked, save, onSaved, onClose }: Props) {
  const time = useRef<HTMLInputElement>(null)
  const [date, setDate] = useState('')
  const [startTime, setStartTime] = useState('')
  const [dateError, setDateError] = useState<string | null>(null)
  const [timeError, setTimeError] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const today = seoulToday()

  const submit = async () => {
    // 시간을 일부만 입력하면 값이 비어 있어 시간을 정하지 않은 것과 구분되지 않는다
    const unfinished = time.current?.validity.badInput ? '시간을 끝까지 입력하거나 비우세요.' : null
    const problem = dateProblem(date, today)
    setDateError(problem)
    setTimeError(unfinished)
    setError('')
    if (problem || unfinished) return
    setSaving(true)
    try {
      await save({ date, startTime: startTime || null })
      onSaved()
    } catch (reason) {
      setError(errorMessage(reason))
      setSaving(false)
    }
  }

  return (
    <Dialog
      title="후보 올리기"
      action="올리기"
      busyAction="올리는 중"
      busy={saving}
      onSubmit={submit}
      onClose={onClose}
    >
      <div className="field">
        <p id="candidate-date-label" className="label">
          날짜
        </p>
        <Calendar
          value={date}
          today={today}
          max={lastDate(today)}
          marked={marked}
          labelledBy="candidate-date-label"
          describedBy="candidate-date-help"
          onChange={(next) => {
            setDate(next)
            setDateError(null)
          }}
        />
        <p id="candidate-date-help" className={dateError ? 'help error' : 'help'} aria-live="polite">
          {dateError ?? (date ? `${formatDate({ date, startTime: null }, today)}을 골랐어요.` : '오늘부터 1년 안에서 고르세요.')}
        </p>
      </div>
      <Field
        id="candidate-time"
        label="만남 시간"
        optional
        help="한국 시간입니다. 정하지 않았으면 비워 두세요."
        error={timeError}
      >
        {(control) => (
          <input
            {...control}
            ref={time}
            type="time"
            value={startTime}
            onChange={(event) => {
              setStartTime(event.target.value)
              setTimeError(null)
            }}
          />
        )}
      </Field>
      {error && <Notice message={error} />}
    </Dialog>
  )
}
