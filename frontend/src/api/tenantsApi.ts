import type { TenantSummary, TenantsResponse } from '../types/tenant'
import http from './http'

export async function getAuthorizedTenants(): Promise<TenantSummary[]> {
  const response = await http.get<TenantsResponse>('/v1/tenants')
  return response.data.tenants
}
