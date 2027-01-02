import Icon from './Icon'

/** 화면 안에 놓는 오류 안내다. 동작의 결과는 Toast 로 알린다. */
export default function Notice({ message }: { message: string }) {
  return (
    <div className="notice" role="alert">
      <Icon name="alert" />
      <p>{message}</p>
    </div>
  )
}
