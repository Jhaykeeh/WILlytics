import { useEffect, useState } from 'react'
import { getCategories, getCycles, getRootCauseTags } from '../api/system'

export default function useMetadata() {
  const [cycles, setCycles] = useState([])
  const [categories, setCategories] = useState([])
  const [tags, setTags] = useState([])

  useEffect(() => {
    Promise.all([getCycles(), getCategories(), getRootCauseTags()])
      .then(([cycleData, categoryData, tagData]) => {
        setCycles(cycleData)
        setCategories(categoryData)
        setTags(tagData)
      })
      .catch(() => {})
  }, [])

  return { cycles, categories, tags }
}
