import { useCallback, useEffect, useState } from 'react'

/** load 는 useCallback 으로 고정해야 한다. 바뀔 때마다 다시 불러온다. */
export function useLoad<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T>()
  const [error, setError] = useState<unknown>()

  const reload = useCallback(
    () =>
      load().then(
        (next) => {
          setData(next)
          setError(undefined)
        },
        (reason) => {
          setData(undefined)
          setError(reason)
        },
      ),
    [load],
  )

  useEffect(() => {
    void reload()
  }, [reload])

  return { data, setData, error, reload }
}
