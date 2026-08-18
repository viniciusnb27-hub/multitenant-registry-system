export interface Pessoa {
  id: number
  nome: string
  cpf: string
  dataNascimento: string | null
  email: string | null
  version: number
  createdAt: string
  updatedAt: string
}

export interface PessoaCreateRequest {
  nome: string
  cpf: string
  dataNascimento: string | null
  email: string | null
}

export interface PessoaUpdateRequest extends PessoaCreateRequest {
  version: number
}

export type PessoaSortField = 'nome' | 'cpf' | 'createdAt'
export type SortDirection = 'asc' | 'desc'

export interface PessoaListParams {
  page: number
  size: number
  nome?: string
  cpf?: string
  sort?: `${PessoaSortField},${SortDirection}`
}
