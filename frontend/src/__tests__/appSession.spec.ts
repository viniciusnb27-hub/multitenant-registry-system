import {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import { configureApplicationSession } from '@/appSession'
import http, { resetHttpSessionConfiguration } from '@/api/http'
import { createAppRouter } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { useTenantStore } from '@/stores/tenant'
import { SESSION_STORAGE_KEYS } from '@/utils/storage'

const originalAdapter = http.defaults.adapter

function failingAdapter(status: number): AxiosAdapter {
  return async (config) => {
    const response: AxiosResponse = {
      data: {},
      status,
      statusText: 'Unauthorized',
      headers: new AxiosHeaders(),
      config,
    }

    throw new AxiosError(
      `Request failed with status code ${status}`,
      AxiosError.ERR_BAD_REQUEST,
      config,
      undefined,
      response,
    )
  }
}

function successfulAdapter(inspect: (config: InternalAxiosRequestConfig) => void): AxiosAdapter {
  return async (config) => {
    inspect(config)
    return {
      data: {},
      status: 200,
      statusText: 'OK',
      headers: new AxiosHeaders(),
      config,
    }
  }
}

describe('application session coordination', () => {
  beforeEach(() => {
    sessionStorage.clear()
    resetHttpSessionConfiguration()
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
    resetHttpSessionConfiguration()
  })

  it('encerra um refresh com token expirado sem criar ciclo entre interceptor e router', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-expirado')
    const pinia = createPinia()
    setActivePinia(pinia)
    const router = createAppRouter(createMemoryHistory())
    configureApplicationSession(pinia, router)
    http.defaults.adapter = failingAdapter(401)

    const navigation = router.push('/pessoas')
    const outcome = await Promise.race([
      navigation.then(() => 'completed'),
      new Promise<string>((resolve) => globalThis.setTimeout(() => resolve('timeout'), 2_000)),
    ])

    expect(outcome).toBe('completed')
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('login'))
    expect(useAuthStore(pinia).isAuthenticated).toBe(false)
    expect(sessionStorage.length).toBe(0)
  })

  it('não envia tenant apenas restaurado do storage antes de revalidá-lo pela API', async () => {
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-valido')
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, 'tenant-nao-autorizado')
    const pinia = createPinia()
    setActivePinia(pinia)
    const router = createAppRouter(createMemoryHistory())
    configureApplicationSession(pinia, router)
    const observedTenantIds: Array<string | undefined> = []
    http.defaults.adapter = successfulAdapter((config) => {
      observedTenantIds.push(AxiosHeaders.from(config.headers).get('X-Tenant-ID')?.toString())
    })

    await http.get('/v1/beneficiarios')

    const tenantStore = useTenantStore(pinia)
    tenantStore.$patch({
      tenants: [{ id: 'unimed-curitiba', nome: 'Unimed Curitiba' }],
      activeTenantId: 'unimed-curitiba',
    })
    await http.get('/v1/beneficiarios')

    expect(observedTenantIds).toEqual([undefined, 'unimed-curitiba'])
  })

  it('remove os dois headers das requisições feitas após logout', async () => {
    const pinia = createPinia()
    setActivePinia(pinia)
    const router = createAppRouter(createMemoryHistory())
    configureApplicationSession(pinia, router)
    const authStore = useAuthStore(pinia)
    const tenantStore = useTenantStore(pinia)
    authStore.$patch({
      accessToken: 'jwt-valido',
      user: {
        id: 3,
        nome: 'Fabrício',
        username: 'fabricio',
        roles: ['TENANT_OPERATOR'],
        tenants: [{ id: 'unimed-curitiba', nome: 'Unimed Curitiba' }],
      },
      isInitialized: true,
    })
    tenantStore.$patch({
      tenants: [{ id: 'unimed-curitiba', nome: 'Unimed Curitiba' }],
      activeTenantId: 'unimed-curitiba',
    })
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-valido')
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, 'unimed-curitiba')
    let observedHeaders = new AxiosHeaders()
    http.defaults.adapter = successfulAdapter((config) => {
      observedHeaders = AxiosHeaders.from(config.headers)
    })

    authStore.logout()
    await http.get('/v1/beneficiarios')

    expect(authStore.user).toBeNull()
    expect(tenantStore.activeTenant).toBeNull()
    expect(sessionStorage.length).toBe(0)
    expect(observedHeaders.has('Authorization')).toBe(false)
    expect(observedHeaders.has('X-Tenant-ID')).toBe(false)
  })
})
