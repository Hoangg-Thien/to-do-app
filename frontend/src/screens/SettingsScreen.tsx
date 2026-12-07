import type { Label } from '../api/types'

// Khung tạm của Task 6; Task 10 làm đầy đủ.
export default function SettingsScreen(_props: { labels: Label[]; onLabelsChanged: () => void; onLoggedOut: () => void }) {
  return (
    <main className="screen">
      <h1 className="screen-title">Cài đặt</h1>
    </main>
  )
}
