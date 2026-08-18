import { describe, expect, it } from 'vitest'

import {
  formatLocalDate,
  isFutureLocalDate,
  normalizeOptionalLocalDate,
  todayLocalDate,
} from '../date'

describe('utilitários de data local', () => {
  const referenceDate = new Date(2026, 7, 18, 23, 59, 59)

  it('gera a data local sem converter para UTC', () => {
    expect(todayLocalDate(referenceDate)).toBe('2026-08-18')
  })

  it('compara LocalDate sem criar Date com fuso horário', () => {
    expect(isFutureLocalDate('2026-08-19', referenceDate)).toBe(true)
    expect(isFutureLocalDate('2026-08-18', referenceDate)).toBe(false)
    expect(isFutureLocalDate('', referenceDate)).toBe(false)
  })

  it('normaliza uma data opcional vazia para null', () => {
    expect(normalizeOptionalLocalDate('  ')).toBeNull()
    expect(normalizeOptionalLocalDate(' 2026-08-18 ')).toBe('2026-08-18')
  })

  it('formata LocalDate para exibição sem conversão de fuso', () => {
    expect(formatLocalDate('2026-08-18')).toBe('18/08/2026')
    expect(formatLocalDate(null)).toBe('—')
    expect(formatLocalDate('valor-inválido')).toBe('valor-inválido')
  })
})
