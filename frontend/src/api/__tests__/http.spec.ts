import {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { useAuthStore } from '../../stores/auth'
import { useTenantStore } from '../../stores/tenant'
import { SESSION_STORAGE_KEYS } from '../../utils/storage'
import http, { configureHttpSession, resetHttpSessionConfiguration } from '../http'

const originalAdapter = http.defaults.adapter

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

function failingAdapter(status: number): AxiosAdapter {
  return async (config) => {
    const response: AxiosResponse = {
      data: {},
      status,
      statusText: status === 401 ? 'Unauthorized' : 'Forbidden',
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

describe('HTTP interceptors', () => {
  beforeEach(() => {
    sessionStorage.clear()
    setActivePinia(createPinia())
    resetHttpSessionConfiguration()
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
    resetHttpSessionConfiguration()
  })

  it('envia Bearer somente quando existe token na auth store', async () => {
    const observedAuthorization: Array<string | undefined> = []
    http.defaults.adapter = successfulAdapter((config) => {
      observedAuthorization.push(AxiosHeaders.from(config.headers).get('Authorization')?.toString())
    })

    configureHttpSession({
      getAccessToken: () => 'jwt-de-teste',
      getActiveTenantId: () => null,
      onUnauthorized: vi.fn(),
    })
    await http.get('/v1/pessoas')

    configureHttpSession({
      getAccessToken: () => null,
      getActiveTenantId: () => null,
      onUnauthorized: vi.fn(),
    })
    await http.get('/v1/pessoas')

    expect(observedAuthorization).toEqual(['Bearer jwt-de-teste', undefined])
  })

  it('não envia credenciais de tenant nem Bearer no login', async () => {
    const observedHeaders: Array<{
      authorization?: string
      path: string
      tenantId?: string
    }> = []
    http.defaults.adapter = successfulAdapter((config) => {
      const headers = AxiosHeaders.from(config.headers)
      const authorization = headers.get('Authorization')?.toString()
      const tenantId = headers.get('X-Tenant-ID')?.toString()
      observedHeaders.push({
        path: config.url ?? '',
        ...(authorization ? { authorization } : {}),
        ...(tenantId ? { tenantId } : {}),
      })
    })
    configureHttpSession({
      getAccessToken: () => 'jwt-de-teste',
      getActiveTenantId: () => 'unimed-curitiba',
      onUnauthorized: vi.fn(),
    })

    await http.get('/v1/beneficiarios')
    await http.get('/v1/beneficiarios/43')
    await http.get('/v1/beneficiariosFake')
    await http.get('/v1/pessoas')
    await http.get('/v1/auth/me')
    await http.get('/v1/tenants')
    await http.post('/v1/auth/login', { username: 'u', password: 'p' })

    expect(observedHeaders).toEqual([
      {
        path: '/v1/beneficiarios',
        authorization: 'Bearer jwt-de-teste',
        tenantId: 'unimed-curitiba',
      },
      {
        path: '/v1/beneficiarios/43',
        authorization: 'Bearer jwt-de-teste',
        tenantId: 'unimed-curitiba',
      },
      { path: '/v1/beneficiariosFake', authorization: 'Bearer jwt-de-teste' },
      { path: '/v1/pessoas', authorization: 'Bearer jwt-de-teste' },
      { path: '/v1/auth/me', authorization: 'Bearer jwt-de-teste' },
      { path: '/v1/tenants', authorization: 'Bearer jwt-de-teste' },
      { path: '/v1/auth/login' },
    ])
  })

  it('não envia Bearer nem tenant para uma URL absoluta fora da origem da API', async () => {
    const observedHeaders: AxiosHeaders[] = []
    http.defaults.adapter = successfulAdapter((config) => {
      observedHeaders.push(AxiosHeaders.from(config.headers))
    })
    configureHttpSession({
      getAccessToken: () => 'jwt-de-teste',
      getActiveTenantId: () => 'unimed-curitiba',
      onUnauthorized: vi.fn(),
    })

    await http.get('https://example.invalid/api/v1/beneficiarios')
    await http.get('//example.invalid/api/v1/beneficiarios')

    expect(observedHeaders).toHaveLength(2)
    for (const headers of observedHeaders) {
      expect(headers.has('Authorization')).toBe(false)
      expect(headers.has('X-Tenant-ID')).toBe(false)
    }
  })

  it('limpa a sessão uma única vez no 401 de requisição autenticada', async () => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()
    authStore.$patch({
      accessToken: 'jwt-expirado',
      user: {
        id: 2,
        nome: 'Osvaldo',
        username: 'osvaldo',
        roles: ['TENANT_OPERATOR'],
        tenants: [{ id: 'unimed-curitiba', nome: 'Unimed Curitiba' }],
      },
      isInitialized: true,
    })
    tenantStore.$patch({
      tenants: [{ id: 'unimed-curitiba', nome: 'Unimed Curitiba' }],
      activeTenantId: 'unimed-curitiba',
    })
    sessionStorage.setItem(SESSION_STORAGE_KEYS.accessToken, 'jwt-expirado')
    sessionStorage.setItem(SESSION_STORAGE_KEYS.activeTenantId, 'unimed-curitiba')
    const onUnauthorized = vi.fn(() => authStore.clearSession())
    http.defaults.adapter = failingAdapter(401)
    configureHttpSession({
      getAccessToken: () => authStore.accessToken,
      getActiveTenantId: () => tenantStore.activeTenantId,
      onUnauthorized,
    })

    await expect(http.get('/v1/auth/me')).rejects.toBeInstanceOf(AxiosError)

    expect(onUnauthorized).toHaveBeenCalledOnce()
    expect(authStore.isAuthenticated).toBe(false)
    expect(tenantStore.hasActiveTenant).toBe(false)
    expect(sessionStorage.length).toBe(0)
  })

  it('coordena respostas 401 simultâneas sem repetir a limpeza da sessão', async () => {
    let releaseUnauthorized: (() => void) | undefined
    const unauthorizedHandled = new Promise<void>((resolve) => {
      releaseUnauthorized = resolve
    })
    const onUnauthorized = vi.fn(() => unauthorizedHandled)
    http.defaults.adapter = failingAdapter(401)
    configureHttpSession({
      getAccessToken: () => 'jwt-expirado',
      getActiveTenantId: () => null,
      onUnauthorized,
    })

    const requests = [http.get('/v1/auth/me'), http.get('/v1/tenants')]
    await vi.waitFor(() => expect(onUnauthorized).toHaveBeenCalledOnce())
    releaseUnauthorized?.()
    await Promise.allSettled(requests)

    expect(onUnauthorized).toHaveBeenCalledOnce()
  })

  it('não aplica o tratamento global ao 401 do login', async () => {
    const onUnauthorized = vi.fn()
    http.defaults.adapter = failingAdapter(401)
    configureHttpSession({
      getAccessToken: () => 'token-anterior',
      getActiveTenantId: () => null,
      onUnauthorized,
    })

    await expect(
      http.post('/v1/auth/login', { username: 'invalido', password: 'invalida' }),
    ).rejects.toBeInstanceOf(AxiosError)

    expect(onUnauthorized).not.toHaveBeenCalled()
  })

  it('ignora 401 tardio de uma sessão anterior', async () => {
    let currentToken = 'token-antigo'
    const onUnauthorized = vi.fn()
    http.defaults.adapter = async (config) => {
      currentToken = 'token-novo'
      return failingAdapter(401)(config)
    }
    configureHttpSession({
      getAccessToken: () => currentToken,
      getActiveTenantId: () => null,
      onUnauthorized,
    })

    await expect(http.get('/v1/pessoas')).rejects.toBeInstanceOf(AxiosError)

    expect(currentToken).toBe('token-novo')
    expect(onUnauthorized).not.toHaveBeenCalled()
  })

  it('preserva a sessão quando o backend retorna 403', async () => {
    const onUnauthorized = vi.fn()
    http.defaults.adapter = failingAdapter(403)
    configureHttpSession({
      getAccessToken: () => 'jwt-valido',
      getActiveTenantId: () => 'unimed-curitiba',
      onUnauthorized,
    })

    await expect(http.get('/v1/beneficiarios')).rejects.toBeInstanceOf(AxiosError)

    expect(onUnauthorized).not.toHaveBeenCalled()
  })
})
