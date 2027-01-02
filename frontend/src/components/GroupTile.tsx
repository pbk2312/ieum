const COLORS = 6

/** 모임 사진이 없어 첫 글자로 모임을 알아보게 한다. */
export default function GroupTile({ id, name }: { id: number; name: string }) {
  return (
    <span className={`group-tile tone-${id % COLORS}`} aria-hidden="true">
      {Array.from(name)[0]}
    </span>
  )
}
