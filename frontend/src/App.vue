<script setup lang="ts">
import { RouterView } from 'vue-router'

import LoadingIndicator from './components/LoadingIndicator.vue'
import { useAuthStore } from './stores/auth'

const authStore = useAuthStore()
</script>

<template>
  <main
    v-if="authStore.isLoading && !authStore.isInitialized"
    class="app-initialization"
    aria-label="Inicialização da aplicação"
  >
    <LoadingIndicator label="Restaurando sua sessão…" />
  </main>
  <RouterView v-else />
</template>
