<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

import TenantSelector from './TenantSelector.vue'

const authStore = useAuthStore()
const router = useRouter()

const userInitials = computed(() => {
  const name = authStore.user?.nome.trim() ?? ''

  if (!name) {
    return 'U'
  }

  return name
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toLocaleUpperCase('pt-BR'))
    .join('')
})

async function handleLogout(): Promise<void> {
  authStore.logout()
  await router.replace('/login')
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__brand">
      <span class="app-header__brand-mark" aria-hidden="true">M</span>
      <div>
        <strong>Multitenant Registry</strong>
        <span>Gestão integrada</span>
      </div>
    </div>

    <div class="app-header__actions">
      <TenantSelector />

      <div class="app-header__user">
        <span class="app-header__avatar" aria-hidden="true">{{ userInitials }}</span>
        <span class="app-header__identity">
          <strong>{{ authStore.user?.nome }}</strong>
          <small>@{{ authStore.user?.username }}</small>
        </span>
      </div>

      <button class="button button--secondary button--compact" type="button" @click="handleLogout">
        Sair
      </button>
    </div>
  </header>
</template>
