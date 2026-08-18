import type {
  Beneficiario,
  BeneficiarioCreateRequest,
  BeneficiarioListParams,
  BeneficiarioPage,
  BeneficiarioUpdateRequest,
} from '../types/beneficiario'
import http from './http'

const RESOURCE_PATH = '/v1/beneficiarios'

export async function listBeneficiarios(
  params: BeneficiarioListParams,
  signal?: AbortSignal,
): Promise<BeneficiarioPage> {
  const response = await http.get<BeneficiarioPage>(RESOURCE_PATH, { params, signal })
  return response.data
}

export async function getBeneficiario(id: number, signal?: AbortSignal): Promise<Beneficiario> {
  const response = await http.get<Beneficiario>(`${RESOURCE_PATH}/${id}`, { signal })
  return response.data
}

export async function createBeneficiario(
  request: BeneficiarioCreateRequest,
): Promise<Beneficiario> {
  const response = await http.post<Beneficiario>(RESOURCE_PATH, request)
  return response.data
}

export async function updateBeneficiario(
  id: number,
  request: BeneficiarioUpdateRequest,
): Promise<Beneficiario> {
  const response = await http.put<Beneficiario>(`${RESOURCE_PATH}/${id}`, request)
  return response.data
}

export async function deleteBeneficiario(id: number, signal?: AbortSignal): Promise<void> {
  await http.delete(`${RESOURCE_PATH}/${id}`, { signal })
}
