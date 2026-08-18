export interface TenantSummary {
  id: string
  nome: string
}

export interface TenantsResponse {
  tenants: TenantSummary[]
}
