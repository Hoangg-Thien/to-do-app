import { useCallback, useState, type ReactNode } from 'react'
import type { Scope } from '../api/types'
import ScopeDialog from '../components/ScopeDialog'

export type AskScope = (title?: string) => Promise<Scope | null>

/** askScope() hiện ScopeDialog và trả về lựa chọn (null = Hủy). Đặt `dialog` vào cây render. */
export function useAskScope(): [AskScope, ReactNode] {
  const [pending, setPending] = useState<{ title: string; resolve: (s: Scope | null) => void } | null>(null)

  const ask = useCallback<AskScope>(
    (title = 'Áp dụng thay đổi cho') => new Promise((resolve) => setPending({ title, resolve })),
    [],
  )

  const dialog = pending && (
    <ScopeDialog title={pending.title} onPick={(scope) => {
      pending.resolve(scope)
      setPending(null)
    }} />
  )
  return [ask, dialog]
}
