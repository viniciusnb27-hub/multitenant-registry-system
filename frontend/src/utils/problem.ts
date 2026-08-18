import axios from 'axios'

import type { ApiProblemDetail } from '../types/problem'

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function isStringRecord(value: unknown): value is Record<string, string> {
  return isRecord(value) && Object.values(value).every((item) => typeof item === 'string')
}

function isApiProblemDetail(value: unknown): value is ApiProblemDetail {
  if (!isRecord(value)) {
    return false
  }

  return (
    typeof value.type === 'string' &&
    typeof value.title === 'string' &&
    typeof value.status === 'number' &&
    typeof value.detail === 'string' &&
    typeof value.instance === 'string' &&
    typeof value.code === 'string' &&
    typeof value.timestamp === 'string' &&
    typeof value.correlationId === 'string' &&
    (value.fieldErrors === undefined || isStringRecord(value.fieldErrors))
  )
}

export function getApiProblem(error: unknown): ApiProblemDetail | null {
  if (!axios.isAxiosError<unknown>(error) || !isApiProblemDetail(error.response?.data)) {
    return null
  }

  return error.response.data
}

export function getApiErrorStatus(error: unknown): number | null {
  return axios.isAxiosError<unknown>(error) ? (error.response?.status ?? null) : null
}

export function getApiErrorMessage(
  error: unknown,
  fallback = 'Não foi possível concluir a operação. Tente novamente.',
): string {
  return getApiProblem(error)?.detail || fallback
}
