import Link from './Link'

type Props = { title: string; message: string; href: string; action: string }

export default function Missing({ title, message, href, action }: Props) {
  return (
    <main className="page missing" tabIndex={-1}>
      <h1>{title}</h1>
      <p className="muted">{message}</p>
      <Link className="button primary" href={href}>
        {action}
      </Link>
    </main>
  )
}

export const MissingGathering = () => (
  <Missing
    title="모임을 찾을 수 없습니다."
    message="모임이 없어졌거나 참여하지 않은 모임입니다. 참여하려면 초대 링크를 여세요."
    href="/"
    action="내 모임으로"
  />
)
