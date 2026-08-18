import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { getAuthorizedTenants } from '../api/tenantsApi'
import type { Nullable } from '../types/common'
import type { TenantSummary } from '../types/tenant'
import {
  readSessionValue,
  removeSessionValue,
  SESSION_STORAGE_KEYS,
  writeSessionValue,
} from '../utils/storage'

export const useTenantStore = defineStore('tenant', () => {
  const tenants = ref<TenantSummary[]>([])
  const activeTenantId = ref<Nullable<string>>(
    readSessionValue(SESSION_STORAGE_KEYS.activeTenantId),
  )
  const isLoading = ref(false)
  const contextVersion = ref(0)

  const activeTenant = computed<Nullable<TenantSummary>>(() => {
    return tenants.value.find((tenant) => tenant.id === activeTenantId.value) ?? null
  })
  const hasActiveTenant = computed(() => activeTenant.value !== null)

  function applyActiveTenant(tenantId: string | null): void {
    if (activeTenantId.value !== tenantId) {
      activeTenantId.value = tenantId
      contextVersion.value += 1
    }

    if (tenantId) {
      writeSessionValue(SESSION_STORAGE_KEYS.activeTenantId, tenantId)
    } else {
      removeSessionValue(SESSION_STORAGE_KEYS.activeTenantId)
    }
  }

  function reconcileActiveTenant(savedTenantId: string | null): void {
    const firstTenant = tenants.value[0]

    if (!firstTenant) {
      applyActiveTenant(null)
      return
    }

    if (tenants.value.length === 1) {
      applyActiveTenant(firstTenant.id)
      return
    }

    const savedTenantIsAuthorized = tenants.value.some((tenant) => tenant.id === savedTenantId)
    applyActiveTenant(savedTenantIsAuthorized ? savedTenantId : firstTenant.id)
  }

  async function loadTenants(): Promise<void> {
    isLoading.value = true
    const savedTenantId = readSessionValue(SESSION_STORAGE_KEYS.activeTenantId)

    try {
      tenants.value = await getAuthorizedTenants()
      reconcileActiveTenant(savedTenantId)
    } catch (error: unknown) {
      clear()
      throw error
    } finally {
      isLoading.value = false
    }
  }

  function selectTenant(tenantId: string): void {
    if (!tenants.value.some((tenant) => tenant.id === tenantId)) {
      throw new Error('O tenant selecionado não está disponível para este usuário.')
    }

    applyActiveTenant(tenantId)
  }

  function clear(): void {
    const hadTenantContext = tenants.value.length > 0 || activeTenantId.value !== null
    tenants.value = []
    activeTenantId.value = null
    removeSessionValue(SESSION_STORAGE_KEYS.activeTenantId)

    if (hadTenantContext) {
      contextVersion.value += 1
    }
  }

  return {
    tenants,
    activeTenantId,
    isLoading,
    contextVersion,
    activeTenant,
    hasActiveTenant,
    loadTenants,
    selectTenant,
    clear,
  }
})
