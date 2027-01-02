import Logo from '../components/Logo'
import NaverButton from '../components/NaverButton'
import Notice from '../components/Notice'
import Photo from '../components/Photo'
import VoteSample from '../components/VoteSample'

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
      <header className="landing-head">
        <Logo />
      </header>
      <main className="landing-text" tabIndex={-1}>
        <h1>{invited ? '모임에 초대받았어요' : '우리 만나면 뭐 할까요?'}</h1>
        <p className="lead">
          {invited
            ? '로그인하면 초대받은 모임을 보고 바로 참여할 수 있어요.'
            : '모임을 만들어 친구를 부르고, 모두가 되는 날을 투표로 정해요.'}
        </p>
        <div className="login">
          {error ? (
            <>
              <Notice message={error} />
              <button type="button" className="button primary large" onClick={onRetry}>
                다시 시도
              </button>
            </>
          ) : (
            <>
              {failure && <Notice message={failure} />}
              <NaverButton />
            </>
          )}
        </div>
        <p className="fine">
          별명과 프로필 사진만 받습니다. 이메일은 받지 않습니다.
          <br />
          장소 투표와 AI 추천은 준비 중이에요.
        </p>
      </main>
      <div className="landing-scene">
        <Photo name="river-picnic" alt="" sizes="(min-width: 960px) 75vw, 150vw" largeWidth={2400} eager />
        <VoteSample />
      </div>
    </div>
  )
}
