import Link from '../components/Link'
import NaverButton from '../components/NaverButton'
import Notice from '../components/Notice'
import Photo from '../components/Photo'

type Props = {
  /** 네이버에서 로그인하지 못하고 돌아왔을 때의 안내다. */
  failure: string | null
  /** 초대 링크로 들어왔으면 true 다. */
  invited: boolean
  /** 서버에 연결하지 못했을 때의 안내다. */
  error: string
  onRetry: () => void
}

export default function Landing({ failure, invited, error, onRetry }: Props) {
  return (
    <div className="landing">
      <Photo name="river-picnic" alt="" sizes="max(100vw, 150vh)" largeWidth={2400} eager />
      <header className="bar">
        <Link className="logo" href="/">
          이음
        </Link>
      </header>
      <main className="intro" tabIndex={-1}>
        <h1>
          우리 만나면 <span>뭐 할까요?</span>
        </h1>
        <p>갈 곳과 코스를 직접 올리거나 AI에게 추천받고, 투표로 함께 정해요.</p>
        <div className="login">
          {error ? (
            <>
              <Notice message={error} />
              <button type="button" className="button primary" onClick={onRetry}>
                다시 시도
              </button>
            </>
          ) : (
            <>
              {failure && <Notice message={failure} />}
              {invited && <Notice message="로그인하면 초대받은 모임을 볼 수 있어요." tone="done" />}
              <NaverButton />
            </>
          )}
        </div>
        <p className="fine">
          별명과 프로필 사진만 받습니다. 이메일은 받지 않습니다.
          <br />
          장소, 투표, AI 추천은 준비 중이에요.
        </p>
      </main>
    </div>
  )
}
