export function interviewRoomLink(record) {
  const id = record.recordId ?? record.id
  return record.mode === 'AGENT' ? '/interview/agent/' + id : '/interview/' + id
}

export function interviewRecordLink(record) {
  if (record.status === 'IN_PROGRESS') return interviewRoomLink(record)
  return '/interview/' + (record.recordId ?? record.id) + '/report'
}

export function interviewStatusLabel(status) {
  if (status === 'COMPLETED') return '已完成'
  if (status === 'ABORTED') return '已中止'
  return '进行中'
}

export function interviewStatusType(status) {
  if (status === 'COMPLETED') return 'success'
  if (status === 'ABORTED') return 'info'
  return 'warning'
}
