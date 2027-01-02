import { useId, useRef, type ReactNode, type Ref, type ToggleEvent } from 'react'
import Icon, { type IconName } from './Icon'

export type MenuItem = { label: string; icon: IconName; danger?: boolean; run: () => void }

type Props = {
  items: MenuItem[]
  /** 아이콘만 있는 버튼이면 반드시 넣는다. */
  label?: string
  className?: string
  triggerRef?: Ref<HTMLButtonElement>
  children?: ReactNode
}

const GAP = 6
const ITEM_HEIGHT = 44
const PADDING = 16

export default function Menu({ items, label, className = 'icon-button', triggerRef, children }: Props) {
  const id = useId()
  const menu = useRef<HTMLDivElement>(null)

  // 최상위 층에 뜨는 메뉴라 버튼 옆 자리를 문서 좌표로 직접 정한다
  const place = (event: ToggleEvent<HTMLDivElement>) => {
    const trigger = document.querySelector(`[popovertarget="${CSS.escape(id)}"]`)
    if (event.newState !== 'open' || !trigger) return
    const { top, bottom, right } = trigger.getBoundingClientRect()
    const height = items.length * ITEM_HEIGHT + PADDING
    const above = bottom + GAP + height > innerHeight && top > height + GAP
    event.currentTarget.style.top = `${scrollY + (above ? top - GAP - height : bottom + GAP)}px`
    event.currentTarget.style.right = `${document.documentElement.clientWidth - right}px`
    event.currentTarget.style.transformOrigin = above ? 'bottom right' : 'top right'
  }

  return (
    <>
      <button ref={triggerRef} type="button" className={className} aria-label={label} popoverTarget={id}>
        {children ?? <Icon name="more" />}
      </button>
      <div ref={menu} id={id} className="menu" popover="auto" onBeforeToggle={place}>
        {items.map(({ label: text, icon, danger, run }) => (
          <button
            key={text}
            type="button"
            className={danger ? 'danger' : undefined}
            onClick={() => {
              menu.current?.hidePopover()
              // 대화상자를 닫으면 이 버튼으로 초점이 돌아와야 한다
              document.querySelector<HTMLElement>(`[popovertarget="${CSS.escape(id)}"]`)?.focus()
              run()
            }}
          >
            <Icon name={icon} size={18} />
            {text}
          </button>
        ))}
      </div>
    </>
  )
}
