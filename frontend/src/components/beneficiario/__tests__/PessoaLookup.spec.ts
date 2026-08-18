import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import type { PageResponse } from '@/types/common'
import type { Pessoa } from '@/types/pessoa'
import PessoaLookup from '../PessoaLookup.vue'

const { listPessoasMock } = vi.hoisted(() => ({ listPessoasMock: vi.fn() }))

vi.mock('@/api/pessoasApi', () => ({ listPessoas: listPessoasMock }))

function person(id: number, nome: string): Pessoa {
  return {
    id,
    nome,
    cpf: '52998224725',
    dataNascimento: null,
    email: null,
    version: 0,
    createdAt: '2024-01-01T10:00:00Z',
    updatedAt: '2024-01-01T10:00:00Z',
  }
}

function pageOf(content: Pessoa[]): PageResponse<Pessoa> {
  return {
    content,
    page: 0,
    size: 10,
    totalElements: content.length,
    totalPages: 1,
    first: true,
    last: true,
  }
}

function deferred<T>(): { promise: Promise<T>; resolve: (value: T) => void } {
  let resolvePromise: ((value: T) => void) | undefined
  const promise = new Promise<T>((resolve) => {
    resolvePromise = resolve
  })
  return { promise, resolve: (value) => resolvePromise?.(value) }
}

describe('PessoaLookup', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    listPessoasMock.mockReset()
  })

  afterEach(() => vi.useRealTimers())

  it('usa debounce, paginação e ignora uma busca obsoleta assim que o texto muda', async () => {
    const firstSearch = deferred<PageResponse<Pessoa>>()
    const secondSearch = deferred<PageResponse<Pessoa>>()
    listPessoasMock
      .mockReturnValueOnce(firstSearch.promise)
      .mockReturnValueOnce(secondSearch.promise)
    const wrapper = mount(PessoaLookup, { props: { modelValue: null } })
    const input = wrapper.get<HTMLInputElement>('input[type="search"]')

    await input.setValue('Ana')
    await vi.advanceTimersByTimeAsync(400)
    expect(listPessoasMock).toHaveBeenCalledTimes(1)

    await input.setValue('Bruna')
    expect(wrapper.text()).toContain('Buscando Pessoas')
    expect(wrapper.text()).not.toContain('Nenhuma Pessoa encontrada')
    firstSearch.resolve(pageOf([person(1, 'Ana Antiga')]))
    await flushPromises()
    expect(wrapper.text()).not.toContain('Ana Antiga')

    await vi.advanceTimersByTimeAsync(400)
    secondSearch.resolve(pageOf([person(2, 'Bruna Atual')]))
    await flushPromises()

    expect(wrapper.text()).toContain('Bruna Atual')
    expect(listPessoasMock).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, size: 10, nome: 'Bruna', sort: 'nome,asc' }),
      expect.any(AbortSignal),
    )
  })

  it('seleciona explicitamente uma Pessoa e emite somente seu id', async () => {
    listPessoasMock.mockResolvedValue(pageOf([person(2, 'Bruna Atual')]))
    const wrapper = mount(PessoaLookup, { props: { modelValue: null } })

    await wrapper.get('input[type="search"]').setValue('Bruna')
    await vi.advanceTimersByTimeAsync(400)
    await flushPromises()
    await wrapper.get('.person-lookup__results button').trigger('click')

    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([2])
    expect(wrapper.emitted('select')?.[0]).toEqual([
      { id: 2, nome: 'Bruna Atual', cpf: '52998224725' },
    ])
  })
})
