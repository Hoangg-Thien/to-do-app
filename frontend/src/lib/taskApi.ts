import { api, json } from '../api/client'
import type { Item } from '../api/types'

/** Tick xong một việc; buổi lặp luôn chỉ đánh xong buổi đó (THIS), gọi theo ngày gốc. */
export function setDone(item: Item, done: boolean) {
  return item.seriesId == null
    ? api(`/tasks/${item.taskId}`, json('PATCH', { done }))
    : api(`/series/${item.seriesId}/occurrences/${item.occurrenceDate}?scope=THIS`, json('PATCH', { done }))
}
