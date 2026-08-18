import type { LoginCredentials, LoginResponse, MeResponse } from '../types/auth'
import http from './http'

export async function login(credentials: LoginCredentials): Promise<LoginResponse> {
  const response = await http.post<LoginResponse>('/v1/auth/login', credentials)
  return response.data
}

export async function getCurrentUser(): Promise<MeResponse> {
  const response = await http.get<MeResponse>('/v1/auth/me')
  return response.data
}
