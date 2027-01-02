import Link from './Link'

export default function Logo() {
  return (
    <Link className="logo" href="/">
      <svg viewBox="0 0 26 16" width="26" height="16" fill="none" stroke="currentColor" strokeWidth="3" aria-hidden="true">
        <circle cx="8" cy="8" r="6" />
        <circle cx="18" cy="8" r="6" />
      </svg>
      이음
    </Link>
  )
}
