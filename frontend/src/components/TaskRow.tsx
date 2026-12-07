import type { Item, Label } from '../api/types'
import Icon from './Icon'

type Props = {
  item: Item
  labels: Label[]
  showTime?: boolean
  onToggle: (item: Item) => void
  onOpen: (item: Item) => void
  actions?: React.ReactNode
}

export default function TaskRow({ item, labels, showTime, onToggle, onOpen, actions }: Props) {
  const label = labels.find((l) => l.id === item.labelId)
  return (
    <li className={`item${item.done ? ' done' : ''}`}>
      <button type="button" role="checkbox" aria-checked={item.done} aria-label={`Xong: ${item.title}`}
        className="item-check" onClick={() => onToggle(item)}>
        <span className="box"><Icon name="check" size={16} /></span>
      </button>
      <button type="button" className="item-body" onClick={() => onOpen(item)}>
        {showTime && <span className="item-time">{item.startTime}</span>}
        <span className="item-main">
          <span className="item-title">{item.title}</span>
          {(label || item.endTime) && (
            <span className="item-meta">
              {label && <><span className="label-dot" style={{ background: label.color }} />{label.name}</>}
              {item.endTime && <span>đến {item.endTime}</span>}
            </span>
          )}
        </span>
        <span className="item-icons">
          {item.startTime && item.remindMinutes != null && <span role="img" aria-label="Có nhắc"><Icon name="bell" size={16} /></span>}
          {item.seriesId != null && <span role="img" aria-label="Lặp hằng tuần"><Icon name="repeat" size={16} /></span>}
          {item.isDeadline && <span role="img" aria-label="Deadline"><Icon name="flag" size={16} /></span>}
        </span>
      </button>
      {actions && <div className="item-actions">{actions}</div>}
    </li>
  )
}
