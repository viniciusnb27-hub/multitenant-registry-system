import { createPinia, setActivePinia } from 'pinia'
import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { getCurrentUser, login as requestLogin } from '../../api/authApi'
import { getAuthorizedTenants } from '../../api/tenantsApi'
import type { AuthenticatedUser, LoginResponse } from '../../types/auth'
import { SESSION_STORAGE_KEYS } from '../../utils/storage'
import { useAuthStore } from '../auth'
import { useTenantStore } from '../tenant'

vi.mock('../../api/authApi', () => ({
  login: vi.fn(),
  getCurrentUser: vi.fn(),
}))

vi.mock('../../api/tenantsApi', () => ({
  getAuthorizedTenants: vi.fn(),
}))

const curitiba = { id: 'unimed-curitiba', nome: 'Unimed Curitiba' }
const osvaldo: AuthenticatedUser = {
  id: 2,
  nome: 'Osvaldo',
  username: 'osvaldo',
  roles: ['TENANT_OPERATOR'],
  tenants: [curitiba],
}
const admin: AuthenticatedUser = {
  id: 1,
  nome: 'Administrador',
  username: 'admin',
  roles: ['GLOBAL_ADMIN', 'TENANT_OPERATOR'],
  tenants: [curitiba],
}
const loginResponse: LoginResponse = {
  accessToken: 'jwt-de-teste',
  tokenType: 'Bearer',
  expiresIn: 3600,
  user: osvaldo,
}
const mockedLogin = vi.mocked(requestLogin)
const mockedGetCurrentUser = vi.mocked(getCurrentUser)
const mockedGetAuthorizedTenants = vi.mocked(getAuthorizedTenants)

function httpError(status: number): AxiosError {
  const response: AxiosResponse = {
    data: {},
    status,
    statusText: status === 401 ? 'Unauthorized' : 'Forbidden',
    headers: new AxiosHeaders(),
    config: { headers: new AxiosHeaders() },
  }

  return new AxiosError(
    `Request failed with status code ${status}`,
    AxiosError.ERR_BAD_REQUEST,
    response.config,
    undefined,
    response,
  )
}

describe('auth store', () => {
  beforeEach(() => {
    sessionStorage.clear()
    setActivePinia(createPinia())
    mockedLogin.mockReset()
    mockedGetCurrentUser.mockReset()
    mockedGetAuthorizedTenants.mockReset()
  })

  it('autentica, persiste somente o token e inicializa os tenants', async () => {
    mockedLogin.mockResolvedValue(loginResponse)
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba])
    const store = useAuthStore()

    await store.login({ username: 'osvaldo', password: 'senha-de-teste' })

    expect(store.accessToken).toBe('jwt-de-teste')
    expect(store.user).toEqual(osvaldo)
    expect(store.isAuthenticated).toBe(true)
    expect(store.isTenantOperator).toBe(true)
    expect(store.isGlobalAdmin).toBe(false)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.accessToken)).toBe('jwt-de-teste')
    expect(sessionStorage.length).toBe(2)
    expect(useTenantStore().activeTenantId).toBe(curitiba.id)
  })

  it('restaura uma sessão válida consultando o backend e sem decodificar o JWT', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-restaurado')
    mockedGetCurrentUser.mockResolvedValue({ user: osvaldo })
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba])
    const store = useAuthStore()

    const restored = await store.restoreSession()

    expect(restored).toBe(true)
    expect(mockedGetCurrentUser).toHaveBeenCalledOnce()
    expect(mockedGetAuthorizedTenants).toHaveBeenCalledOnce()
    expect(mockedGetCurrentUser.mock.invocationCallOrder[0]).toBeLessThan(
      mockedGetAuthorizedTenants.mock.invocationCallOrder[0] ?? Number.MAX_SAFE_INTEGER,
    )
    expect(store.user).toEqual(osvaldo)
    expect(store.isAuthenticated).toBe(true)
  })

  it('descarta token e tenant quando a restauração da sessão falha', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-expirado')
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, curitiba.id)
    mockedGetCurrentUser.mockRejectedValue(httpError(401))
    const store = useAuthStore()

    const restored = await store.restoreSession()

    expect(restored).toBe(false)
    expect(store.isAuthenticated).toBe(false)
    expect(store.user).toBeNull()
    expect(sessionStorage.length).toBe(0)
  })

  it('preserva a autenticação quando tenants retorna 403 durante a restauração', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-valido')
    mockedGetCurrentUser.mockResolvedValue({ user: osvaldo })
    mockedGetAuthorizedTenants.mockRejectedValue(httpError(403))
    const store = useAuthStore()

    await expect(store.restoreSession()).rejects.toBeInstanceOf(AxiosError)

    expect(store.accessToken).toBe('jwt-valido')
    expect(store.user).toEqual(osvaldo)
    expect(store.isAuthenticated).toBe(true)
    expect(sessionStorage.getItem(SESSION_STORAGE_KEYS.accessToken)).toBe('jwt-valido')
  })

  it('deriva as permissões exclusivamente das roles retornadas pelo backend', () => {
    const store = useAuthStore()

    store.$patch({ accessToken: 'jwt-admin', user: admin, isInitialized: true })

    expect(store.isGlobalAdmin).toBe(true)
    expect(store.isTenantOperator).toBe(true)
  })

  it('remove sessão de autenticação e tenant no logout', async () => {
    mockedLogin.mockResolvedValue(loginResponse)
    mockedGetAuthorizedTenants.mockResolvedValue([curitiba])
    const store = useAuthStore()
    await store.login({ username: 'osvaldo', password: 'senha-de-teste' })

    store.logout()

    expect(store.accessToken).toBeNull()
    expect(store.user).toBeNull()
    expect(store.isAuthenticated).toBe(false)
    expect(useTenantStore().tenants).toEqual([])
    expect(sessionStorage.length).toBe(0)
  })
})
