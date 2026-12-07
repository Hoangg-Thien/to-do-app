import type { Scope } from '../api/types'

type Props = { title: string; onPick: (scope: Scope | null) => void }

/** Hỏi "Chỉ lần này" hay "Từ giờ về sau" khi sửa hoặc xóa một buổi lặp. */
export default function ScopeDialog({ title, onPick }: Props) {
  return (
    <div className="backdrop center" onClick={(e) => e.target === e.currentTarget && onPick(null)}
      onKeyDown={(e) => e.key === 'Escape' && onPick(null)}>
      <div className="dialog" role="dialog" aria-modal="true" aria-label={title}>
        <h2>{title}</h2>
        <p className="hint">Đây là lịch lặp hằng tuần.</p>
        <div className="stack">
          <button type="button" className="btn btn-primary" autoFocus onClick={() => onPick('THIS')}>Chỉ lần này</button>
          <button type="button" className="btn" onClick={() => onPick('FOLLOWING')}>Từ giờ về sau</button>
          <button type="button" className="btn btn-ghost" onClick={() => onPick(null)}>Hủy</button>
        </div>
      </div>
    </div>
  )
}
