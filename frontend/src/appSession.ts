import type { Pinia } from 'pinia'
import type { Router } from 'vue-router'

import { configureHttpSession } from './api/http'
import { useAuthStore } from './stores/auth'
import { useTenantStore } from './stores/tenant'

export function configureApplicationSession(pinia: Pinia, router: Router): void {
  const authStore = useAuthStore(pinia)
  const tenantStore = useTenantStore(pinia)
  let redirectScheduled = false

  configureHttpSession({
    getAccessToken: () => authStore.accessToken,
    getActiveTenantId: () => tenantStore.activeTenant?.id ?? null,
    onUnauthorized: () => {
      authStore.clearSession()

      if (redirectScheduled || router.currentRoute.value.name === 'login') {
        return
      }

      redirectScheduled = true
      globalThis.setTimeout(() => {
        if (router.currentRoute.value.name === 'login') {
          redirectScheduled = false
          return
        }

        void router
          .replace({ name: 'login' })
          .catch(() => undefined)
          .finally(() => {
            redirectScheduled = false
          })
      }, 0)
    },
  })
}
