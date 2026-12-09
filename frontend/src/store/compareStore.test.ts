import { beforeEach, describe, expect, it } from 'vitest'
import { MAX_COMPARE, useCompareStore } from './compareStore'

const car = (n: number) => ({ id: `id${n}`, title: `Car ${n}`, thumbUrl: null })

describe('compare store', () => {
  beforeEach(() => useCompareStore.getState().clear())

  it('adds up to three distinct cars and refuses a fourth', () => {
    const s = useCompareStore.getState()
    expect(s.add(car(1))).toBe(true)
    expect(s.add(car(1))).toBe(true) // adding the same car again is harmless
    expect(s.add(car(2))).toBe(true)
    expect(s.add(car(3))).toBe(true)
    expect(useCompareStore.getState().items).toHaveLength(MAX_COMPARE)
    expect(useCompareStore.getState().add(car(4))).toBe(false)
    expect(useCompareStore.getState().items.map((i) => i.id)).toEqual(['id1', 'id2', 'id3'])
  })

  it('removes and clears', () => {
    const s = useCompareStore.getState()
    s.add(car(1)); s.add(car(2))
    useCompareStore.getState().remove('id1')
    expect(useCompareStore.getState().has('id1')).toBe(false)
    expect(useCompareStore.getState().has('id2')).toBe(true)
    useCompareStore.getState().clear()
    expect(useCompareStore.getState().items).toHaveLength(0)
  })
})
