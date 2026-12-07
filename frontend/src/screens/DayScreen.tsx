import type { Label } from '../api/types'
import { formatDayTitle } from '../lib/dates'

// Khung tạm của Task 6; Task 7 làm đầy đủ.
export default function DayScreen({ date }: { date: string; isToday: boolean; labels: Label[]; onBack?: () => void }) {
  return (
    <main className="screen">
      <h1 className="screen-title">{formatDayTitle(date)}</h1>
    </main>
  )
}
