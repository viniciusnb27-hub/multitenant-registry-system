import { AxiosHeaders, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { createPessoa, deletePessoa, getPessoa, listPessoas, updatePessoa } from '../pessoasApi'
import http, { configureHttpSession, resetHttpSessionConfiguration } from '../http'

const originalAdapter = http.defaults.adapter

function adapter(inspect: (config: InternalAxiosRequestConfig) => void): AxiosAdapter {
  return async (config) => {
    inspect(config)
    return {
      data:
        config.method === 'get' && config.url === '/v1/pessoas'
          ? {
              content: [],
              page: 0,
              size: 20,
              totalElements: 0,
              totalPages: 0,
              first: true,
              last: true,
            }
          : config.method === 'delete'
            ? undefined
            : {
                id: 1,
                nome: 'Ana Lima',
                cpf: '52998224725',
                dataNascimento: null,
                email: null,
                version: 0,
                createdAt: '2026-08-18T12:00:00Z',
                updatedAt: '2026-08-18T12:00:00Z',
              },
      status: config.method === 'post' ? 201 : config.method === 'delete' ? 204 : 200,
      statusText: 'OK',
      headers: new AxiosHeaders(),
      config,
    }
  }
}

describe('pessoasApi', () => {
  beforeEach(() => {
    resetHttpSessionConfiguration()
    configureHttpSession({
      getAccessToken: () => 'jwt-teste',
      getActiveTenantId: () => 'unimed-curitiba',
      onUnauthorized: vi.fn(),
    })
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
    resetHttpSessionConfiguration()
  })

  it('envia paginação, filtros e sort no contrato real sem X-Tenant-ID', async () => {
    let observedConfig: InternalAxiosRequestConfig | undefined
    http.defaults.adapter = adapter((config) => {
      observedConfig = config
    })

    await listPessoas({
      page: 2,
      size: 50,
      nome: 'Ana',
      cpf: '529',
      sort: 'createdAt,desc',
    })

    expect(observedConfig?.url).toBe('/v1/pessoas')
    expect(observedConfig?.params).toEqual({
      page: 2,
      size: 50,
      nome: 'Ana',
      cpf: '529',
      sort: 'createdAt,desc',
    })
    expect(AxiosHeaders.from(observedConfig?.headers).has('X-Tenant-ID')).toBe(false)
  })

  it('usa os cinco endpoints e mantém version apenas no update', async () => {
    const requests: InternalAxiosRequestConfig[] = []
    http.defaults.adapter = adapter((config) => requests.push(config))

    await getPessoa(7)
    await createPessoa({
      nome: 'Ana Lima',
      cpf: '52998224725',
      dataNascimento: null,
      email: null,
    })
    await updatePessoa(7, {
      nome: 'Ana Lima',
      cpf: '52998224725',
      dataNascimento: '1990-01-01',
      email: 'ana@example.com',
      version: 4,
    })
    await deletePessoa(7)

    expect(requests.map(({ method, url }) => [method, url])).toEqual([
      ['get', '/v1/pessoas/7'],
      ['post', '/v1/pessoas'],
      ['put', '/v1/pessoas/7'],
      ['delete', '/v1/pessoas/7'],
    ])
    expect(JSON.parse(String(requests[1]?.data))).not.toHaveProperty('version')
    expect(JSON.parse(String(requests[2]?.data))).toMatchObject({ version: 4 })
    for (const request of requests) {
      expect(AxiosHeaders.from(request.headers).has('X-Tenant-ID')).toBe(false)
    }
  })
})
