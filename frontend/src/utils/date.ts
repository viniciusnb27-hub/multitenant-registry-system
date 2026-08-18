function pad(value: number): string {
  return String(value).padStart(2, '0')
}

export function todayLocalDate(now = new Date()): string {
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

export function isFutureLocalDate(value: string, now = new Date()): boolean {
  return value !== '' && value > todayLocalDate(now)
}

export function normalizeOptionalLocalDate(value: string): string | null {
  const normalized = value.trim()
  return normalized === '' ? null : normalized
}

export function formatLocalDate(value: string | null): string {
  if (!value) {
    return '—'
  }

  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  if (!match) {
    return value
  }

  const [, year, month, day] = match
  return `${day}/${month}/${year}`
}
