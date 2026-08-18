import axios, { AxiosHeaders, type AxiosError, type InternalAxiosRequestConfig } from 'axios'

interface HttpSessionBindings {
  getAccessToken: () => string | null
  getActiveTenantId: () => string | null
  onUnauthorized: () => void | Promise<void>
}

interface RequestLocation {
  baseURL?: string
  url?: string
}

const EMPTY_SESSION_BINDINGS: HttpSessionBindings = {
  getAccessToken: () => null,
  getActiveTenantId: () => null,
  onUnauthorized: () => undefined,
}

let sessionBindings = EMPTY_SESSION_BINDINGS
let unauthorizedRequest: Promise<void> | null = null

const ABSOLUTE_URL_PATTERN = /^(?:[a-z][a-z\d+.-]*:)?\/\//iu

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    Accept: 'application/json',
  },
})

function pathnameOf(value: string): string {
  try {
    return new URL(value, 'http://frontend.local').pathname
  } catch {
    return value
  }
}

function requestPath(location: RequestLocation): string {
  const requestUrl = location.url ?? ''

  if (ABSOLUTE_URL_PATTERN.test(requestUrl)) {
    return pathnameOf(requestUrl)
  }

  const basePath = pathnameOf(location.baseURL ?? '')
  const relativePath = pathnameOf(requestUrl)
  return `/${basePath}/${relativePath}`.replace(/\/{2,}/gu, '/')
}

function isForeignAbsoluteRequest(location: RequestLocation): boolean {
  const requestUrl = location.url ?? ''

  if (!ABSOLUTE_URL_PATTERN.test(requestUrl)) {
    return false
  }

  const browserOrigin =
    typeof window === 'undefined' ? 'http://frontend.local' : window.location.origin
  const apiOrigin = new URL(location.baseURL || '/', browserOrigin).origin
  return new URL(requestUrl, browserOrigin).origin !== apiOrigin
}

function endpointPath(location: RequestLocation, endpoint: string): string {
  const basePath = pathnameOf(location.baseURL ?? '')
  return `/${basePath}/v1/${endpoint}`.replace(/\/{2,}/gu, '/')
}

export function isTenantScopedRequest(location: RequestLocation): boolean {
  if (isForeignAbsoluteRequest(location)) {
    return false
  }

  const path = requestPath(location)
  const beneficiaryPath = endpointPath(location, 'beneficiarios')
  return path === beneficiaryPath || path.startsWith(`${beneficiaryPath}/`)
}

function isLoginRequest(location: RequestLocation): boolean {
  if (isForeignAbsoluteRequest(location)) {
    return false
  }

  const path = requestPath(location).replace(/\/$/u, '')
  return path === endpointPath(location, 'auth/login')
}

export function configureHttpSession(bindings: HttpSessionBindings): void {
  sessionBindings = bindings
}

export function resetHttpSessionConfiguration(): void {
  sessionBindings = EMPTY_SESSION_BINDINGS
  unauthorizedRequest = null
}

http.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const headers = AxiosHeaders.from(config.headers)
  const accessToken = sessionBindings.getAccessToken()

  if (accessToken && !isLoginRequest(config) && !isForeignAbsoluteRequest(config)) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  } else {
    headers.delete('Authorization')
  }

  if (isTenantScopedRequest(config)) {
    const activeTenantId = sessionBindings.getActiveTenantId()

    if (activeTenantId) {
      headers.set('X-Tenant-ID', activeTenantId)
    } else {
      headers.delete('X-Tenant-ID')
    }
  } else {
    headers.delete('X-Tenant-ID')
  }

  config.headers = headers
  return config
})

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const currentAccessToken = sessionBindings.getAccessToken()
    const requestAuthorization = AxiosHeaders.from(error.config?.headers).get('Authorization')
    const belongsToCurrentSession =
      Boolean(currentAccessToken) && requestAuthorization === `Bearer ${currentAccessToken}`

    if (
      error.response?.status === 401 &&
      belongsToCurrentSession &&
      !isLoginRequest(error.config ?? {})
    ) {
      unauthorizedRequest ??= Promise.resolve(sessionBindings.onUnauthorized()).finally(() => {
        unauthorizedRequest = null
      })

      await unauthorizedRequest
    }

    return Promise.reject(error)
  },
)

export default http
