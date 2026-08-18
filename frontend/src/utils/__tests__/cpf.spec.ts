import { describe, expect, it } from 'vitest'

import { formatCpf, isCpfComplete, normalizeCpf } from '../cpf'

describe('utilitários de CPF', () => {
  it('remove caracteres que não são dígitos', () => {
    expect(normalizeCpf(' 529.982.247-25 ')).toBe('52998224725')
  })

  it.each([
    ['', ''],
    ['5', '5'],
    ['5299', '529.9'],
    ['5299822', '529.982.2'],
    ['5299822472', '529.982.247-2'],
    ['52998224725', '529.982.247-25'],
    ['52998224725123', '529.982.247-25'],
  ])('formata parcialmente %s como %s', (value, expected) => {
    expect(formatCpf(value)).toBe(expected)
  })

  it('verifica somente se os onze dígitos foram preenchidos', () => {
    expect(isCpfComplete('529.982.247-25')).toBe(true)
    expect(isCpfComplete('529.982.247-2')).toBe(false)
    expect(isCpfComplete('529982247251')).toBe(false)
  })
})
