import { useCallback, useEffect, useState } from 'react'
import { api } from './api/client'
import type { Label } from './api/types'
import Icon, { type IconName } from './components/Icon'
import { todayVN } from './lib/dates'
import DayScreen from './screens/DayScreen'
import LoginScreen from './screens/LoginScreen'
import SettingsScreen from './screens/SettingsScreen'
import WeekScreen from './screens/WeekScreen'

type Tab = 'today' | 'week' | 'settings'
const TABS: { id: Tab; label: string; icon: IconName }[] = [
  { id: 'today', label: 'Hôm nay', icon: 'today' },
  { id: 'week', label: 'Tuần', icon: 'week' },
  { id: 'settings', label: 'Cài đặt', icon: 'settings' },
]

export default function App() {
  const [auth, setAuth] = useState<'checking' | 'in' | 'out'>('checking')
  const [tab, setTab] = useState<Tab>('today')
  const [dayDate, setDayDate] = useState<string | null>(null) // khác null = đang mở một ngày từ màn Tuần
  const [labels, setLabels] = useState<Label[]>([])

  const loadLabels = useCallback(() => {
    api<Label[]>('/labels').then(setLabels).catch(() => {})
  }, [])

  useEffect(() => {
    api('/auth/me').then(() => setAuth('in')).catch(() => setAuth('out'))
    const onUnauthorized = () => setAuth('out')
    window.addEventListener('unauthorized', onUnauthorized)
    return () => window.removeEventListener('unauthorized', onUnauthorized)
  }, [])

  useEffect(() => {
    if (auth === 'in') loadLabels()
  }, [auth, loadLabels])

  if (auth === 'checking') return null
  if (auth === 'out') return <LoginScreen onLoggedIn={() => setAuth('in')} />

  function selectTab(t: Tab) {
    setTab(t)
    setDayDate(null)
  }

  return (
    <div className="app">
      {dayDate ? (
        <DayScreen key={dayDate} date={dayDate} isToday={dayDate === todayVN()} labels={labels} onBack={() => setDayDate(null)} />
      ) : tab === 'today' ? (
        <DayScreen key="today" date={todayVN()} isToday labels={labels} />
      ) : tab === 'week' ? (
        <WeekScreen onOpenDay={setDayDate} />
      ) : (
        <SettingsScreen labels={labels} onLabelsChanged={loadLabels} onLoggedOut={() => setAuth('out')} />
      )}
      <nav className="tabbar" aria-label="Chuyển màn hình">
        <div className="tabbar-inner">
          {TABS.map((t) => (
            <button key={t.id} type="button" className="tab" aria-current={tab === t.id && !dayDate ? 'page' : undefined}
              onClick={() => selectTab(t.id)}>
              <Icon name={t.icon} size={24} />
              {t.label}
            </button>
          ))}
        </div>
      </nav>
    </div>
  )
}
