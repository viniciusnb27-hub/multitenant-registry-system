import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import PessoasView from '../PessoasView.vue'

const { authStoreMock, deletePessoaMock, getApiProblemMock, listPessoasMock } = vi.hoisted(() => ({
  authStoreMock: { isGlobalAdmin: true },
  deletePessoaMock: vi.fn(),
  getApiProblemMock: vi.fn(),
  listPessoasMock: vi.fn(),
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => authStoreMock,
}))

vi.mock('@/api/pessoasApi', () => ({
  listPessoas: listPessoasMock,
  deletePessoa: deletePessoaMock,
}))

vi.mock('@/utils/problem', () => ({
  getApiProblem: getApiProblemMock,
  getApiErrorMessage: (_error: unknown, fallback?: string) => fallback ?? 'Erro na operação.',
}))

const pessoa = {
  id: 5,
  nome: 'Ana Lima',
  cpf: '52998224725',
  dataNascimento: '1990-01-01',
  email: 'ana@example.com',
  version: 1,
  createdAt: '2026-08-18T12:00:00Z',
  updatedAt: '2026-08-18T12:00:00Z',
}

function pageResponse() {
  return {
    content: [pessoa],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
    first: true,
    last: true,
  }
}

interface MountedView {
  router: Router
  wrapper: VueWrapper
}

async function mountView(): Promise<MountedView> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/pessoas', name: 'pessoas', component: PessoasView },
      { path: '/pessoas/nova', name: 'pessoa-nova', component: { template: '<div />' } },
      { path: '/pessoas/:id/editar', name: 'pessoa-editar', component: { template: '<div />' } },
    ],
  })
  await router.push('/pessoas')
  await router.isReady()
  const wrapper = mount(PessoasView, { global: { plugins: [router] } })
  await flushPromises()
  return { router, wrapper }
}

describe('PessoasView', () => {
  beforeEach(() => {
    authStoreMock.isGlobalAdmin = true
    listPessoasMock.mockReset().mockResolvedValue(pageResponse())
    deletePessoaMock.mockReset().mockResolvedValue(undefined)
    getApiProblemMock.mockReset().mockReturnValue(null)
  })

  afterEach(() => vi.useRealTimers())

  it('lista a página do backend e mostra ações somente para GLOBAL_ADMIN', async () => {
    const { wrapper } = await mountView()

    expect(wrapper.text()).toContain('Ana Lima')
    expect(wrapper.text()).toContain('529.982.247-25')
    expect(wrapper.text()).toContain('01/01/1990')
    expect(wrapper.text()).toContain('Nova Pessoa')
    expect(wrapper.text()).toContain('Editar')
    expect(wrapper.text()).toContain('Excluir')
    expect(listPessoasMock).toHaveBeenCalledWith(
      { page: 0, size: 20, sort: 'nome,asc' },
      expect.any(AbortSignal),
    )

    wrapper.unmount()
    authStoreMock.isGlobalAdmin = false
    const operatorView = await mountView()

    expect(operatorView.wrapper.text()).toContain('Ana Lima')
    expect(operatorView.wrapper.text()).not.toContain('Nova Pessoa')
    expect(operatorView.wrapper.text()).not.toContain('Editar')
    expect(operatorView.wrapper.text()).not.toContain('Excluir')
  })

  it('aplica debounce, normaliza filtros e reinicia na primeira página', async () => {
    vi.useFakeTimers()
    const { wrapper } = await mountView()
    listPessoasMock.mockClear()

    await wrapper.get<HTMLInputElement>('#pessoas-filtro-nome').setValue('  Ana  ')
    await wrapper.get<HTMLInputElement>('#pessoas-filtro-cpf').setValue('529.9')
    expect(listPessoasMock).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(400)
    await flushPromises()

    expect(listPessoasMock).toHaveBeenCalledOnce()
    expect(listPessoasMock).toHaveBeenCalledWith(
      { page: 0, size: 20, nome: 'Ana', cpf: '5299', sort: 'nome,asc' },
      expect.any(AbortSignal),
    )
  })

  it('solicita ao backend a próxima página sem paginar no cliente', async () => {
    listPessoasMock.mockResolvedValue({
      ...pageResponse(),
      totalElements: 21,
      totalPages: 2,
      last: false,
    })
    const { wrapper } = await mountView()

    await wrapper.get('button[aria-label="Próxima página"]').trigger('click')
    await flushPromises()

    expect(listPessoasMock).toHaveBeenLastCalledWith(
      { page: 1, size: 20, sort: 'nome,asc' },
      expect.any(AbortSignal),
    )

    await wrapper.get('#pessoas-sort-field').setValue('createdAt')
    await wrapper.get('#pessoas-sort-direction').setValue('desc')
    await flushPromises()

    expect(listPessoasMock).toHaveBeenLastCalledWith(
      { page: 0, size: 20, sort: 'createdAt,desc' },
      expect.any(AbortSignal),
    )
  })

  it('confirma a exclusão e mostra PERSON_IN_USE sem remover a linha', async () => {
    const error = new Error('conflict')
    deletePessoaMock.mockRejectedValueOnce(error)
    getApiProblemMock.mockReturnValueOnce({
      code: 'PERSON_IN_USE',
      correlationId: 'correlation-person',
    })
    const { wrapper } = await mountView()

    await wrapper.get('.button--danger').trigger('click')
    expect(wrapper.text()).toContain('Deseja realmente excluir Ana Lima?')

    await wrapper.get('.dialog__button--danger').trigger('click')
    await flushPromises()

    expect(deletePessoaMock).toHaveBeenCalledWith(5)
    expect(wrapper.text()).toContain('possui Beneficiários vinculados')
    expect(wrapper.text()).toContain('Ana Lima')
  })
})
