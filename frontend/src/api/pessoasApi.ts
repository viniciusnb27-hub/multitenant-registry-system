import { http } from './http'
import type { PageResponse } from '../types/common'
import type {
  Pessoa,
  PessoaCreateRequest,
  PessoaListParams,
  PessoaUpdateRequest,
} from '../types/pessoa'

const PESSOAS_PATH = '/v1/pessoas'

export async function listPessoas(
  params: PessoaListParams,
  signal?: AbortSignal,
): Promise<PageResponse<Pessoa>> {
  const response = await http.get<PageResponse<Pessoa>>(PESSOAS_PATH, { params, signal })
  return response.data
}

export async function getPessoa(id: number, signal?: AbortSignal): Promise<Pessoa> {
  const response = await http.get<Pessoa>(`${PESSOAS_PATH}/${id}`, { signal })
  return response.data
}

export async function createPessoa(request: PessoaCreateRequest): Promise<Pessoa> {
  const response = await http.post<Pessoa>(PESSOAS_PATH, request)
  return response.data
}

export async function updatePessoa(id: number, request: PessoaUpdateRequest): Promise<Pessoa> {
  const response = await http.put<Pessoa>(`${PESSOAS_PATH}/${id}`, request)
  return response.data
}

export async function deletePessoa(id: number): Promise<void> {
  await http.delete(`${PESSOAS_PATH}/${id}`)
}
