import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import PessoaFormView from '../PessoaFormView.vue'

const {
  authStoreMock,
  createPessoaMock,
  getApiErrorMessageMock,
  getApiProblemMock,
  getPessoaMock,
  updatePessoaMock,
} = vi.hoisted(() => ({
  authStoreMock: { isGlobalAdmin: true },
  createPessoaMock: vi.fn(),
  getApiErrorMessageMock: vi.fn(),
  getApiProblemMock: vi.fn(),
  getPessoaMock: vi.fn(),
  updatePessoaMock: vi.fn(),
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => authStoreMock,
}))

vi.mock('@/api/pessoasApi', () => ({
  createPessoa: createPessoaMock,
  getPessoa: getPessoaMock,
  updatePessoa: updatePessoaMock,
}))

vi.mock('@/utils/problem', () => ({
  getApiProblem: getApiProblemMock,
  getApiErrorMessage: getApiErrorMessageMock,
}))

const pessoa = {
  id: 5,
  nome: 'Ana Lima',
  cpf: '52998224725',
  dataNascimento: null,
  email: null,
  version: 7,
  createdAt: '2026-08-18T12:00:00Z',
  updatedAt: '2026-08-18T12:00:00Z',
}

interface MountedForm {
  router: Router
  wrapper: VueWrapper
}

async function mountForm(path: string): Promise<MountedForm> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/pessoas', name: 'pessoas', component: { template: '<div>Pessoas</div>' } },
      { path: '/pessoas/nova', name: 'pessoa-nova', component: PessoaFormView },
      { path: '/pessoas/:id/editar', name: 'pessoa-editar', component: PessoaFormView },
    ],
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(PessoaFormView, { global: { plugins: [router] } })
  await flushPromises()
  return { router, wrapper }
}

async function fillValidForm(wrapper: VueWrapper): Promise<void> {
  await wrapper.get<HTMLInputElement>('#pessoa-nome').setValue('Ana Lima')
  await wrapper.get<HTMLInputElement>('#pessoa-cpf').setValue('52998224725')
}

describe('PessoaFormView', () => {
  beforeEach(() => {
    authStoreMock.isGlobalAdmin = true
    createPessoaMock.mockReset().mockResolvedValue(pessoa)
    getPessoaMock.mockReset().mockResolvedValue(pessoa)
    updatePessoaMock.mockReset().mockResolvedValue({ ...pessoa, version: 8 })
    getApiProblemMock.mockReset().mockReturnValue(null)
    getApiErrorMessageMock.mockReset().mockReturnValue('Não foi possível concluir a operação.')
  })

  it('cria sem version e navega com feedback de sucesso', async () => {
    const { router, wrapper } = await mountForm('/pessoas/nova')
    await fillValidForm(wrapper)

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(createPessoaMock).toHaveBeenCalledWith({
      nome: 'Ana Lima',
      cpf: '52998224725',
      dataNascimento: null,
      email: null,
    })
    expect(router.currentRoute.value.fullPath).toBe('/pessoas?success=created')
  })

  it('carrega a edição e envia exatamente a version recebida', async () => {
    const { router, wrapper } = await mountForm('/pessoas/5/editar')

    expect(getPessoaMock).toHaveBeenCalledWith(5, expect.any(AbortSignal))
    await wrapper.get<HTMLInputElement>('#pessoa-nome').setValue('Ana Lima Atualizada')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(updatePessoaMock).toHaveBeenCalledWith(5, {
      nome: 'Ana Lima Atualizada',
      cpf: '52998224725',
      dataNascimento: null,
      email: null,
      version: 7,
    })
    expect(router.currentRoute.value.fullPath).toBe('/pessoas?success=updated')
  })

  it('não finge sucesso em STALE_RESOURCE e oferece recarregar', async () => {
    const staleError = new Error('stale')
    updatePessoaMock.mockRejectedValueOnce(staleError)
    getApiProblemMock.mockReturnValueOnce({
      code: 'STALE_RESOURCE',
      correlationId: 'correlation-stale',
    })
    const { router, wrapper } = await mountForm('/pessoas/5/editar')

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/pessoas/5/editar')
    expect(wrapper.text()).toContain('alterado por outra pessoa')
    expect(wrapper.text()).toContain('Recarregar dados')

    await wrapper.get('.alert-action').trigger('click')
    await flushPromises()
    expect(getPessoaMock).toHaveBeenCalledTimes(2)
  })

  it('mantém o formulário em CPF_ALREADY_EXISTS e mostra o Problem Details', async () => {
    createPessoaMock.mockRejectedValueOnce(new Error('cpf duplicate'))
    getApiProblemMock.mockReturnValueOnce({
      code: 'CPF_ALREADY_EXISTS',
      correlationId: 'correlation-cpf',
    })
    getApiErrorMessageMock.mockReturnValueOnce('Já existe uma Pessoa com este CPF.')
    const { router, wrapper } = await mountForm('/pessoas/nova')
    await fillValidForm(wrapper)

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('pessoa-nova')
    expect(wrapper.text()).toContain('Já existe uma Pessoa com este CPF.')
    expect(wrapper.text()).toContain('correlation-cpf')
  })

  it('associa fieldErrors de VALIDATION_ERROR ao campo correspondente', async () => {
    createPessoaMock.mockRejectedValueOnce(new Error('validation'))
    getApiProblemMock.mockReturnValueOnce({
      code: 'VALIDATION_ERROR',
      correlationId: 'correlation-validation',
      fieldErrors: { cpf: 'CPF inválido' },
    })
    const { wrapper } = await mountForm('/pessoas/nova')
    await fillValidForm(wrapper)

    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('CPF inválido')
    expect(wrapper.get('#pessoa-cpf').attributes('aria-invalid')).toBe('true')
  })
})
