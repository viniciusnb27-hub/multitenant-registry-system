import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { nextTick } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { useTenantStore } from '@/stores/tenant'
import type { Beneficiario, BeneficiarioPage } from '@/types/beneficiario'
import BeneficiariosView from '../BeneficiariosView.vue'

const { deleteBeneficiarioMock, listBeneficiariosMock } = vi.hoisted(() => ({
  deleteBeneficiarioMock: vi.fn(),
  listBeneficiariosMock: vi.fn(),
}))

vi.mock('@/api/beneficiariosApi', () => ({
  deleteBeneficiario: deleteBeneficiarioMock,
  listBeneficiarios: listBeneficiariosMock,
}))

function beneficiary(id: number, name: string, registration = `MAT-${id}`): Beneficiario {
  return {
    id,
    pessoa: { id, nome: name, cpf: '52998224725' },
    matricula: registration,
    tipo: 'TITULAR',
    status: 'ATIVO',
    dataAdesao: '2024-01-10',
    version: 0,
    createdAt: '2024-01-10T10:00:00Z',
    updatedAt: '2024-01-10T10:00:00Z',
  }
}

function pageOf(content: Beneficiario[]): BeneficiarioPage {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: content.length > 0 ? 1 : 0,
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

interface MountedView {
  router: Router
  tenantStore: ReturnType<typeof useTenantStore>
  wrapper: VueWrapper
}

async function mountView(): Promise<MountedView> {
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
      { path: '/beneficiarios', name: 'beneficiarios', component: BeneficiariosView },
      {
        path: '/beneficiarios/novo',
        name: 'beneficiario-novo',
        component: { template: '<div>Novo</div>' },
      },
      {
        path: '/beneficiarios/:id/editar',
        name: 'beneficiario-editar',
        component: { template: '<div>Editar</div>' },
      },
    ],
  })
  await router.push('/beneficiarios')
  await router.isReady()

  const wrapper = mount(BeneficiariosView, { global: { plugins: [pinia, router] } })
  return { router, tenantStore, wrapper }
}

describe('BeneficiariosView', () => {
  beforeEach(() => {
    sessionStorage.clear()
    listBeneficiariosMock.mockReset()
    deleteBeneficiarioMock.mockReset()
  })

  it('exibe o tenant ativo e a página retornada pelo backend', async () => {
    listBeneficiariosMock.mockResolvedValue(pageOf([beneficiary(1, 'Ana Curitiba')]))

    const { wrapper } = await mountView()
    await flushPromises()

    expect(wrapper.text()).toContain('Beneficiários — Unimed Curitiba')
    expect(wrapper.text()).toContain('Ana Curitiba')
    expect(wrapper.text()).toContain('529.982.247-25')
    expect(listBeneficiariosMock).toHaveBeenCalledWith(
      expect.objectContaining({ page: 0, size: 20, sort: 'nome,asc' }),
      expect.any(AbortSignal),
    )
  })

  it('envia filtros textuais, status e paginação ao backend', async () => {
    listBeneficiariosMock.mockResolvedValue({
      ...pageOf([beneficiary(1, 'Ana Curitiba')]),
      totalElements: 25,
      totalPages: 2,
      last: false,
    })
    const { wrapper } = await mountView()
    await flushPromises()

    await wrapper.get('input[placeholder="Ex.: João"]').setValue('Ana')
    await wrapper.get('input[placeholder="Ex.: ABC-123"]').setValue('MAT')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(listBeneficiariosMock).toHaveBeenLastCalledWith(
      expect.objectContaining({ nome: 'Ana', matricula: 'MAT', page: 0 }),
      expect.any(AbortSignal),
    )

    await wrapper.findAll('select')[0]?.setValue('ATIVO')
    await flushPromises()
    expect(listBeneficiariosMock).toHaveBeenLastCalledWith(
      expect.objectContaining({ status: 'ATIVO' }),
      expect.any(AbortSignal),
    )

    await wrapper.findAll('select')[1]?.setValue('dataAdesao')
    await wrapper.findAll('select')[2]?.setValue('desc')
    await flushPromises()
    expect(listBeneficiariosMock).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, sort: 'dataAdesao,desc' }),
      expect.any(AbortSignal),
    )

    await wrapper.get('button[aria-label="Próxima página"]').trigger('click')
    await flushPromises()
    expect(listBeneficiariosMock).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 1 }),
      expect.any(AbortSignal),
    )
  })

  it('só remove a linha depois que o backend confirma a exclusão', async () => {
    listBeneficiariosMock
      .mockResolvedValueOnce(pageOf([beneficiary(1, 'Ana Curitiba')]))
      .mockResolvedValueOnce(pageOf([]))
    deleteBeneficiarioMock.mockResolvedValue(undefined)
    const { wrapper } = await mountView()
    await flushPromises()

    const deleteButton = wrapper.findAll('button').find((button) => button.text() === 'Excluir')
    await deleteButton?.trigger('click')
    expect(wrapper.text()).toContain('Ana Curitiba')

    const confirmButton = wrapper
      .findAll('button')
      .find((button) => button.text() === 'Excluir Beneficiário')
    await confirmButton?.trigger('click')
    await flushPromises()

    expect(deleteBeneficiarioMock).toHaveBeenCalledWith(1, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('Beneficiário excluído.')
    expect(wrapper.find('tbody').exists()).toBe(false)
  })

  it('remove imediatamente dados antigos quando o tenant muda', async () => {
    const floridaResponse = deferred<BeneficiarioPage>()
    listBeneficiariosMock
      .mockResolvedValueOnce(pageOf([beneficiary(1, 'Ana Curitiba')]))
      .mockReturnValueOnce(floridaResponse.promise)
    const { tenantStore, wrapper } = await mountView()
    await flushPromises()
    expect(wrapper.text()).toContain('Ana Curitiba')

    tenantStore.selectTenant('unimed-florianopolis')
    await nextTick()

    expect(wrapper.text()).toContain('Beneficiários — Unimed Florianópolis')
    expect(wrapper.text()).not.toContain('Ana Curitiba')

    floridaResponse.resolve(pageOf([beneficiary(2, 'Bruna Florianópolis')]))
    await flushPromises()
    expect(wrapper.text()).toContain('Bruna Florianópolis')
  })

  it('ignora a resposta atrasada do tenant anterior', async () => {
    const curitibaResponse = deferred<BeneficiarioPage>()
    const floridaResponse = deferred<BeneficiarioPage>()
    listBeneficiariosMock
      .mockReturnValueOnce(curitibaResponse.promise)
      .mockReturnValueOnce(floridaResponse.promise)
    const { tenantStore, wrapper } = await mountView()
    await vi.waitFor(() => expect(listBeneficiariosMock).toHaveBeenCalledTimes(1))

    tenantStore.selectTenant('unimed-florianopolis')
    await vi.waitFor(() => expect(listBeneficiariosMock).toHaveBeenCalledTimes(2))
    floridaResponse.resolve(pageOf([beneficiary(2, 'Bruna Florianópolis')]))
    await flushPromises()
    curitibaResponse.resolve(pageOf([beneficiary(1, 'Ana Curitiba')]))
    await flushPromises()

    expect(wrapper.text()).toContain('Bruna Florianópolis')
    expect(wrapper.text()).not.toContain('Ana Curitiba')
  })

  it('aborta uma exclusão antiga e não aplica sucesso no novo tenant', async () => {
    const pendingDeletion = deferred<void>()
    listBeneficiariosMock
      .mockResolvedValueOnce(pageOf([beneficiary(1, 'Ana Curitiba')]))
      .mockResolvedValueOnce(pageOf([]))
    deleteBeneficiarioMock.mockReturnValueOnce(pendingDeletion.promise)
    const { tenantStore, wrapper } = await mountView()
    await flushPromises()

    const deleteButton = wrapper.findAll('button').find((button) => button.text() === 'Excluir')
    await deleteButton?.trigger('click')
    const confirmButton = wrapper
      .findAll('button')
      .find((button) => button.text() === 'Excluir Beneficiário')
    await confirmButton?.trigger('click')
    const signal = deleteBeneficiarioMock.mock.calls[0]?.[1] as AbortSignal

    tenantStore.selectTenant('unimed-florianopolis')
    await nextTick()
    expect(signal.aborted).toBe(true)

    pendingDeletion.resolve()
    await flushPromises()
    expect(wrapper.text()).not.toContain('Beneficiário excluído.')
  })
})
