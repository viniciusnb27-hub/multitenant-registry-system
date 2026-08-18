import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { defineComponent, h } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { useTenantStore } from '@/stores/tenant'
import type { BeneficiarioCreateRequest, Beneficiario } from '@/types/beneficiario'
import BeneficiarioFormView from '../BeneficiarioFormView.vue'

const {
  createBeneficiarioMock,
  getApiErrorMessageMock,
  getApiProblemMock,
  getBeneficiarioMock,
  updateBeneficiarioMock,
} = vi.hoisted(() => ({
  createBeneficiarioMock: vi.fn(),
  getBeneficiarioMock: vi.fn(),
  updateBeneficiarioMock: vi.fn(),
  getApiProblemMock: vi.fn((error: { problem?: unknown }) => error.problem ?? null),
  getApiErrorMessageMock: vi.fn(() => 'Erro seguro.'),
}))

vi.mock('@/api/beneficiariosApi', () => ({
  createBeneficiario: createBeneficiarioMock,
  getBeneficiario: getBeneficiarioMock,
  updateBeneficiario: updateBeneficiarioMock,
}))

vi.mock('@/utils/problem', () => ({
  getApiProblem: getApiProblemMock,
  getApiErrorMessage: getApiErrorMessageMock,
}))

const FORM_VALUE: BeneficiarioCreateRequest = {
  pessoaId: 7,
  matricula: 'MAT-010',
  tipo: 'TITULAR',
  status: 'ATIVO',
  dataAdesao: null,
}

const EXISTING_BENEFICIARY: Beneficiario = {
  id: 10,
  pessoa: { id: 7, nome: 'Ana da Silva', cpf: '52998224725' },
  matricula: 'MAT-010',
  tipo: 'TITULAR',
  status: 'ATIVO',
  dataAdesao: null,
  version: 4,
  createdAt: '2024-01-10T10:00:00Z',
  updatedAt: '2024-01-10T10:00:00Z',
}

const BeneficiarioFormStub = defineComponent({
  name: 'BeneficiarioForm',
  emits: ['submit', 'cancel', 'clear-field-error'],
  setup(_, { emit }) {
    return () =>
      h(
        'button',
        { type: 'button', 'data-test': 'submit', onClick: () => emit('submit', FORM_VALUE) },
        'Salvar',
      )
  },
})

async function mountForm(path: string): Promise<{
  router: Router
  tenantStore: ReturnType<typeof useTenantStore>
  wrapper: VueWrapper
}> {
  const pinia = createPinia()
  setActivePinia(pinia)
  const tenantStore = useTenantStore()
  tenantStore.$patch({
    tenants: [
      { id: 'unimed-curitiba', nome: 'Unimed Curitiba' },
      { id: 'unimed-florianopolis', nome: 'Unimed Florianópolis' },
    ],
    activeTenantId: 'unimed-curitiba',
  })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/beneficiarios',
        name: 'beneficiarios',
        component: { template: '<div>Lista</div>' },
      },
      {
        path: '/beneficiarios/novo',
        name: 'beneficiario-novo',
        component: BeneficiarioFormView,
      },
      {
        path: '/beneficiarios/:id/editar',
        name: 'beneficiario-editar',
        component: BeneficiarioFormView,
      },
    ],
  })
  await router.push(path)
  await router.isReady()
  const wrapper = mount(BeneficiarioFormView, {
    global: {
      plugins: [pinia, router],
      stubs: { BeneficiarioForm: BeneficiarioFormStub },
    },
  })
  return { router, tenantStore, wrapper }
}

describe('BeneficiarioFormView', () => {
  beforeEach(() => {
    sessionStorage.clear()
    createBeneficiarioMock.mockReset()
    getBeneficiarioMock.mockReset()
    updateBeneficiarioMock.mockReset()
    getApiProblemMock.mockClear()
    getApiErrorMessageMock.mockClear()
  })

  it('envia a versão obtida no GET ao atualizar, sem adicionar tenant ao body', async () => {
    getBeneficiarioMock.mockResolvedValue(EXISTING_BENEFICIARY)
    updateBeneficiarioMock.mockResolvedValue({ ...EXISTING_BENEFICIARY, version: 5 })
    const { router, wrapper } = await mountForm('/beneficiarios/10/editar')
    await flushPromises()

    await wrapper.get('[data-test="submit"]').trigger('click')
    await flushPromises()

    expect(updateBeneficiarioMock).toHaveBeenCalledWith(10, { ...FORM_VALUE, version: 4 })
    const body = updateBeneficiarioMock.mock.calls[0]?.[1] as object
    expect(Object.hasOwn(body, 'tenantId')).toBe(false)
    expect(router.currentRoute.value.name).toBe('beneficiarios')
    expect(router.currentRoute.value.query.success).toBe('updated')
  })

  it('mantém o formulário aberto e oferece recarga no STALE_RESOURCE', async () => {
    getBeneficiarioMock.mockResolvedValue(EXISTING_BENEFICIARY)
    updateBeneficiarioMock.mockRejectedValue({
      problem: { code: 'STALE_RESOURCE', correlationId: 'corr-stale', fieldErrors: {} },
    })
    const { router, wrapper } = await mountForm('/beneficiarios/10/editar')
    await flushPromises()

    await wrapper.get('[data-test="submit"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('foi alterado por outra pessoa')
    expect(wrapper.text()).toContain('Recarregar dados')
    expect(wrapper.text()).toContain('corr-stale')
    expect(router.currentRoute.value.name).toBe('beneficiario-editar')
  })

  it('cria sem version ou tenant e apresenta conflito de matrícula do tenant atual', async () => {
    createBeneficiarioMock.mockRejectedValue({
      problem: {
        code: 'MATRICULA_ALREADY_EXISTS',
        correlationId: 'corr-matricula',
        fieldErrors: {},
      },
    })
    const { router, wrapper } = await mountForm('/beneficiarios/novo')

    await wrapper.get('[data-test="submit"]').trigger('click')
    await flushPromises()

    expect(createBeneficiarioMock).toHaveBeenCalledWith(FORM_VALUE)
    const body = createBeneficiarioMock.mock.calls[0]?.[0] as object
    expect(Object.hasOwn(body, 'version')).toBe(false)
    expect(Object.hasOwn(body, 'tenantId')).toBe(false)
    expect(wrapper.text()).toContain('Já existe um Beneficiário com esta matrícula')
    expect(wrapper.text()).toContain('corr-matricula')
    expect(router.currentRoute.value.name).toBe('beneficiario-novo')
  })

  it('retorna à lista sem tentar busca global quando o id não existe no tenant', async () => {
    getBeneficiarioMock.mockRejectedValue({
      problem: { code: 'BENEFICIARY_NOT_FOUND', correlationId: 'corr-404' },
    })
    const { router } = await mountForm('/beneficiarios/999/editar')
    await flushPromises()

    expect(getBeneficiarioMock).toHaveBeenCalledWith(999, expect.any(AbortSignal))
    expect(router.currentRoute.value.name).toBe('beneficiarios')
    expect(router.currentRoute.value.query.feedback).toBe('not-found')
  })

  it('abandona com segurança o formulário quando o contexto de tenant muda', async () => {
    getBeneficiarioMock.mockResolvedValue(EXISTING_BENEFICIARY)
    const { router, tenantStore } = await mountForm('/beneficiarios/10/editar')
    await flushPromises()

    tenantStore.selectTenant('unimed-florianopolis')
    await flushPromises()

    expect(router.currentRoute.value.name).toBe('beneficiarios')
    expect(router.currentRoute.value.query.feedback).toBe('tenant-changed')
  })
})
