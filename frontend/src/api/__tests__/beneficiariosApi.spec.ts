import { AxiosHeaders, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, describe, expect, it } from 'vitest'

import {
  createBeneficiario,
  deleteBeneficiario,
  getBeneficiario,
  listBeneficiarios,
  updateBeneficiario,
} from '../beneficiariosApi'
import http, { configureHttpSession, resetHttpSessionConfiguration } from '../http'

const originalAdapter = http.defaults.adapter

function adapter(
  inspect: (config: InternalAxiosRequestConfig) => void,
  data: unknown = {},
): AxiosAdapter {
  return async (config) => {
    inspect(config)
    return {
      data,
      status: 200,
      statusText: 'OK',
      headers: new AxiosHeaders(),
      config,
    }
  }
}

function requestBody(config: InternalAxiosRequestConfig): Record<string, unknown> {
  return typeof config.data === 'string'
    ? (JSON.parse(config.data) as Record<string, unknown>)
    : (config.data as Record<string, unknown>)
}

afterEach(() => {
  http.defaults.adapter = originalAdapter
  resetHttpSessionConfiguration()
})

describe('beneficiariosApi', () => {
  it('envia paginação, filtros e sort pelo contrato real e recebe tenant pela infraestrutura', async () => {
    let observedConfig: InternalAxiosRequestConfig | undefined
    http.defaults.adapter = adapter(
      (config) => {
        observedConfig = config
      },
      {
        content: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
        first: true,
        last: true,
      },
    )
    configureHttpSession({
      getAccessToken: () => 'jwt',
      getActiveTenantId: () => 'unimed-curitiba',
      onUnauthorized: () => undefined,
    })

    await listBeneficiarios({
      page: 0,
      size: 20,
      nome: 'João',
      status: 'ATIVO',
      matricula: 'ABC',
      sort: 'dataAdesao,desc',
    })

    expect(observedConfig?.url).toBe('/v1/beneficiarios')
    expect(observedConfig?.params).toEqual({
      page: 0,
      size: 20,
      nome: 'João',
      status: 'ATIVO',
      matricula: 'ABC',
      sort: 'dataAdesao,desc',
    })
    expect(AxiosHeaders.from(observedConfig?.headers).get('X-Tenant-ID')).toBe('unimed-curitiba')
  })

  it('usa URLs tenant-scoped sem receber tenant como argumento de negócio', async () => {
    const requests: string[] = []
    http.defaults.adapter = adapter((config) => requests.push(`${config.method}:${config.url}`))

    await getBeneficiario(42)
    await deleteBeneficiario(42)

    expect(requests).toEqual(['get:/v1/beneficiarios/42', 'delete:/v1/beneficiarios/42'])
  })

  it('envia somente campos do DTO real na criação e adiciona version apenas no update', async () => {
    const bodies: Record<string, unknown>[] = []
    http.defaults.adapter = adapter((config) => {
      bodies.push(requestBody(config))
    })
    const baseRequest = {
      pessoaId: 7,
      matricula: 'ABC-123',
      tipo: 'TITULAR' as const,
      status: 'ATIVO' as const,
      dataAdesao: null,
    }

    await createBeneficiario(baseRequest)
    await updateBeneficiario(42, { ...baseRequest, version: 3 })

    expect(bodies[0]).toEqual(baseRequest)
    expect(bodies[1]).toEqual({ ...baseRequest, version: 3 })
    expect(Object.hasOwn(bodies[0] ?? {}, 'tenantId')).toBe(false)
    expect(Object.hasOwn(bodies[1] ?? {}, 'tenantId')).toBe(false)
  })
})
