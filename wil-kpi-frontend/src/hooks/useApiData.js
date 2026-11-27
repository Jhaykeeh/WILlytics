import { useCallback, useEffect, useRef, useState } from 'react'

export default function useApiData(loader, dependencies = []) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  const [reloadToken, setReloadToken] = useState(0)
  const loaderRef = useRef(loader)
  const dependenciesKey = JSON.stringify(dependencies)
  const reload = useCallback(() => {
    setLoading(true)
    setReloadToken((token) => token + 1)
  }, [])

  useEffect(() => {
    loaderRef.current = loader
  }, [loader])

  useEffect(() => {
    let active = true
    loaderRef
      .current()
      .then((result) => {
        if (active) {
          setData(result)
          setError(null)
        }
      })
      .catch((err) => {
        if (active) {
          setError(err)
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [dependenciesKey, reloadToken])

  return { data, error, loading, reload, setData, setError }
}
