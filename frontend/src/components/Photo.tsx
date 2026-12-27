type Props = { name: string; alt: string; sizes: string; eager?: boolean; largeWidth?: number }

export default function Photo({ name, alt, sizes, eager = false, largeWidth = 1200 }: Props) {
  return (
    <img
      className="photo"
      src={`/photos/${name}-l.webp`}
      srcSet={`/photos/${name}-s.webp 720w, /photos/${name}-l.webp ${largeWidth}w`}
      sizes={sizes}
      alt={alt}
      loading={eager ? 'eager' : 'lazy'}
      decoding="async"
    />
  )
}
