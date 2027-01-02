import { useRef, useState } from 'react'
import { errorMessage } from '../api/response'
import type { ScheduleSlot } from '../api/schedule'
import { dateProblem, lastDate, seoulToday } from '../schedule'
import Dialog from './Dialog'

type Props = {
  save: (slot: ScheduleSlot) => Promise<void>
  onSaved: () => void
  onClose: () => void
}

export default function ScheduleCandidateDialog({ save, onSaved, onClose }: Props) {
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
      <label htmlFor="candidate-date">날짜</label>
      <input
        id="candidate-date"
        type="date"
        value={date}
        min={today}
        max={lastDate(today)}
        aria-invalid={dateError !== null}
        aria-describedby="candidate-date-help"
        onChange={(event) => {
          setDate(event.target.value)
          setDateError(null)
        }}
      />
      <p id="candidate-date-help" className={dateError ? 'help error' : 'help'} aria-live="polite">
        {dateError ?? '오늘부터 1년 안에서 고르세요.'}
      </p>
      <label htmlFor="candidate-time">만남 시간 (선택)</label>
      <input
        ref={time}
        id="candidate-time"
        type="time"
        value={startTime}
        aria-invalid={timeError !== null}
        aria-describedby="candidate-time-help"
        onChange={(event) => {
          setStartTime(event.target.value)
          setTimeError(null)
        }}
      />
      <p id="candidate-time-help" className={timeError ? 'help error' : 'help'} aria-live="polite">
        {timeError ?? '한국 시간입니다. 정하지 않았으면 비워 두세요.'}
      </p>
      {error && (
        <p className="help error" role="alert">
          {error}
        </p>
      )}
    </Dialog>
  )
}
