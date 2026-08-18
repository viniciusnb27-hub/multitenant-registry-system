import type { PageResponse } from './common'

export type TipoBeneficiario = 'TITULAR' | 'DEPENDENTE'
export type StatusBeneficiario = 'ATIVO' | 'INATIVO'
export type BeneficiarioSortField = 'nome' | 'matricula' | 'status' | 'dataAdesao' | 'createdAt'
export type SortDirection = 'asc' | 'desc'
export type BeneficiarioSort = `${BeneficiarioSortField},${SortDirection}`

export interface BeneficiarioPessoa {
  id: number
  nome: string
  cpf: string
}

export interface Beneficiario {
  id: number
  pessoa: BeneficiarioPessoa
  matricula: string
  tipo: TipoBeneficiario
  status: StatusBeneficiario
  dataAdesao: string | null
  version: number
  createdAt: string
  updatedAt: string
}

export interface BeneficiarioCreateRequest {
  pessoaId: number
  matricula: string
  tipo: TipoBeneficiario
  status: StatusBeneficiario
  dataAdesao: string | null
}

export interface BeneficiarioUpdateRequest extends BeneficiarioCreateRequest {
  version: number
}

export interface BeneficiarioListParams {
  page: number
  size: number
  nome?: string
  status?: StatusBeneficiario
  matricula?: string
  sort?: BeneficiarioSort
}

export type BeneficiarioPage = PageResponse<Beneficiario>
