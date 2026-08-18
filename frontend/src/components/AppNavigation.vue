<script setup lang="ts">
import { storeToRefs } from 'pinia'

import { useAuthStore } from '@/stores/auth'
import { useTenantStore } from '@/stores/tenant'

const authStore = useAuthStore()
const tenantStore = useTenantStore()
const { isTenantOperator } = storeToRefs(authStore)
const { hasActiveTenant } = storeToRefs(tenantStore)
</script>

<template>
  <nav class="app-navigation" aria-label="Navegação principal">
    <RouterLink to="/" class="app-navigation__link">
      <span aria-hidden="true">⌂</span>
      Início
    </RouterLink>
    <RouterLink to="/pessoas" class="app-navigation__link">
      <span aria-hidden="true">◎</span>
      Pessoas
    </RouterLink>
    <RouterLink
      v-if="isTenantOperator && hasActiveTenant"
      to="/beneficiarios"
      class="app-navigation__link"
    >
      <span aria-hidden="true">◇</span>
      Beneficiários
    </RouterLink>
  </nav>
</template>
