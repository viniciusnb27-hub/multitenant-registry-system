import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { getAuthorizedTenants } from '../../api/tenantsApi'
import { SESSION_STORAGE_KEYS } from '../../utils/storage'
import { useTenantStore } from '../tenant'

vi.mock('../../api/tenantsApi', () => ({
  getAuthorizedTenants: vi.fn(),
}))

const curitiba = { id: 'unimed-curitiba', nome: 'Unimed Curitiba' }
const florianopolis = { id: 'unimed-florianopolis', nome: 'Unimed Florianópolis' }
const joinville = { id: 'unimed-joinville', nome: 'Unimed Joinville' }
const mockedGetAuthorizedTenants = vi.mocked(getAuthorizedTenants)

describe('tenant store', () => {
  beforeEach(() => {
    sessionStorage.clear()
    setActivePinia(createPinia())
    mockedGetAuthorizedTenants.mockReset()
  })

  it('mantém contexto vazio quando o usuário não possui tenants', async () => {
    mockedGetAuthorizedTenants.mockResolvedValue([])
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, curitiba.id)
    const store = useTenantStore()

    await store.loadTenants()

    expect(store.tenants).toEqual([])
    expect(store.activeTenant).toBeNull()
    expect(store.hasActiveTenant).toBe(false)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.activeTenantId)).toBeNull()
  })

  it('seleciona e persiste automaticamente o único tenant', async () => {
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba])
    const store = useTenantStore()

    await store.loadTenants()

    expect(store.activeTenant).toEqual(curitiba)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.activeTenantId)).toBe(curitiba.id)
  })

  it('mantém o tenant salvo quando ele pertence à lista autorizada', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, florianopolis.id)
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba, florianopolis])
    const store = useTenantStore()

    await store.loadTenants()

    expect(store.activeTenantId).toBe(florianopolis.id)
  })

  it('usa o primeiro tenant da API quando o tenant salvo não é autorizado', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, joinville.id)
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba, florianopolis])
    const store = useTenantStore()

    await store.loadTenants()

    expect(store.activeTenantId).toBe(curitiba.id)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.activeTenantId)).toBe(curitiba.id)
  })

  it('troca somente para tenant autorizado e incrementa a versão de contexto', async () => {
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba, florianopolis])
    const store = useTenantStore()
    await store.loadTenants()
    const initialVersion = store.contextVersion

    store.selectTenant(florianopolis.id)

    expect(store.activeTenantId).toBe(florianopolis.id)
    expect(store.contextVersion).toBe(initialVersion + 1)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.activeTenantId)).toBe(florianopolis.id)
    expect(() => store.selectTenant(joinville.id)).toThrow('não está disponível')
  })

  it('limpa tenants e persistência no logout', async () => {
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba])
    const store = useTenantStore()
    await store.loadTenants()

    store.clear()

    expect(store.tenants).toEqual([])
    expect(store.activeTenantId).toBeNull()
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.activeTenantId)).toBeNull()
  })
})
