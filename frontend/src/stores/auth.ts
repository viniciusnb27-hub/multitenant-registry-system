import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { getCurrentUser, login as requestLogin } from '../api/authApi'
import type { AuthenticatedUser, LoginCredentials } from '../types/auth'
import type { Nullable } from '../types/common'
import { getApiErrorStatus } from '../utils/problem'
import {
  readSessionValue,
  removeSessionValue,
  SESSION_STORAGE_KEYS,
  writeSessionValue,
} from '../utils/storage'
import { useTenantStore } from './tenant'

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<Nullable<string>>(readSessionValue(SESSION_STORAGE_KEYS.accessToken))
  const user = ref<Nullable<AuthenticatedUser>>(null)
  const isLoading = ref(false)
  const isInitialized = ref(false)

  const isAuthenticated = computed(() => Boolean(accessToken.value && user.value))
  const isGlobalAdmin = computed(() => user.value?.roles.includes('GLOBAL_ADMIN') ?? false)
  const isTenantOperator = computed(() => user.value?.roles.includes('TENANT_OPERATOR') ?? false)

  function clearSession(): void {
    accessToken.value = null
    user.value = null
    isInitialized.value = true
    removeSessionValue(SESSION_STORAGE_KEYS.accessToken)
    useTenantStore().clear()
  }

  async function login(credentials: LoginCredentials): Promise<void> {
    isLoading.value = true
    let credentialsAccepted = false

    try {
      const response = await requestLogin(credentials)
      accessToken.value = response.accessToken
      user.value = response.user
      writeSessionValue(SESSION_STORAGE_KEYS.accessToken, response.accessToken)
      credentialsAccepted = true
      await useTenantStore().loadTenants()
      isInitialized.value = true
    } catch (error: unknown) {
      if (!credentialsAccepted || getApiErrorStatus(error) === 401) {
        clearSession()
      } else {
        isInitialized.value = true
      }
      throw error
    } finally {
      isLoading.value = false
    }
  }

  async function restoreSession(): Promise<boolean> {
    if (isInitialized.value) {
      return isAuthenticated.value
    }

    if (!accessToken.value) {
      clearSession()
      return false
    }

    isLoading.value = true

    try {
      const response = await getCurrentUser()
      user.value = response.user
      await useTenantStore().loadTenants()
      isInitialized.value = true
      return true
    } catch (error: unknown) {
      if (getApiErrorStatus(error) === 401) {
        clearSession()
        return false
      }

      isInitialized.value = true
      throw error
    } finally {
      isLoading.value = false
    }
  }

  function logout(): void {
    clearSession()
  }

  return {
    accessToken,
    user,
    isLoading,
    isInitialized,
    isAuthenticated,
    isGlobalAdmin,
    isTenantOperator,
    login,
    restoreSession,
    logout,
    clearSession,
  }
})
