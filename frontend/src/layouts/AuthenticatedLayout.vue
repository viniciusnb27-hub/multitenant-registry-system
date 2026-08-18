<script setup lang="ts">
import { RouterView } from 'vue-router'

import AppHeader from '@/components/AppHeader.vue'
import AppNavigation from '@/components/AppNavigation.vue'
</script>

<template>
  <div class="authenticated-layout">
    <a class="skip-link" href="#main-content">Ir para o conteúdo principal</a>
    <AppHeader />
    <div class="authenticated-layout__body">
      <AppNavigation />
      <main id="main-content" class="authenticated-layout__content" tabindex="-1">
        <RouterView />
      </main>
    </div>
  </div>
</template>
