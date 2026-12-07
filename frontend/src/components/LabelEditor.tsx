import { useState } from 'react'
import type { Label } from '../api/types'

/** 8 màu cố định; 3 màu đầu trùng các nhãn tạo sẵn. */
const PALETTE = [
  { color: '#2563EB', name: 'Xanh dương' },
  { color: '#16A34A', name: 'Xanh lá' },
  { color: '#D97706', name: 'Cam' },
  { color: '#DC2626', name: 'Đỏ' },
  { color: '#7C3AED', name: 'Tím' },
  { color: '#DB2777', name: 'Hồng' },
  { color: '#0891B2', name: 'Xanh ngọc' },
  { color: '#475569', name: 'Xám' },
]

type Props = {
  label?: Label
  busy: boolean
  onSave: (v: { name: string; color: string }) => void
  onDelete?: () => void
  onCancel: () => void
}

export default function LabelEditor({ label, busy, onSave, onDelete, onCancel }: Props) {
  const [name, setName] = useState(label?.name ?? '')
  const [color, setColor] = useState(label?.color ?? PALETTE[0].color)
  const trimmed = name.trim()

  return (
    <form
      className="label-editor"
      onSubmit={(e) => {
        e.preventDefault()
        if (trimmed) onSave({ name: trimmed, color })
      }}
    >
      <label className="field">
        Tên nhãn
        <input className="input" value={name} maxLength={40} autoFocus onChange={(e) => setName(e.target.value)} />
      </label>
      <div className="field">
        <span id="label-color">Màu</span>
        <div className="chips" role="group" aria-labelledby="label-color">
          {PALETTE.map((p) => (
            <button
              key={p.color}
              type="button"
              className="swatch"
              style={{ background: p.color }}
              aria-label={p.name}
              aria-pressed={color.toUpperCase() === p.color}
              onClick={() => setColor(p.color)}
            />
          ))}
        </div>
      </div>
      <div className="row-gap">
        <button type="submit" className="btn btn-primary" disabled={busy || !trimmed}>Lưu nhãn</button>
        <button type="button" className="btn btn-ghost" onClick={onCancel}>Hủy</button>
        {onDelete && (
          <button type="button" className="btn btn-ghost btn-danger push-right" disabled={busy} onClick={onDelete}>Xóa nhãn</button>
        )}
      </div>
    </form>
  )
}
