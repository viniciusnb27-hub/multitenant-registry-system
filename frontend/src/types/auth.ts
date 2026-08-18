import type { TenantSummary } from './tenant'

export type UserRole = 'GLOBAL_ADMIN' | 'TENANT_OPERATOR'

export interface LoginCredentials {
  username: string
  password: string
}

export interface AuthenticatedUser {
  id: number
  nome: string
  username: string
  roles: UserRole[]
  tenants: TenantSummary[]
}

export interface LoginResponse {
  accessToken: string
  tokenType: 'Bearer' | string
  expiresIn: number
  user: AuthenticatedUser
}

export interface MeResponse {
  user: AuthenticatedUser
}
