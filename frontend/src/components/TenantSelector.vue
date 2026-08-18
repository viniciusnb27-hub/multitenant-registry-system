<script setup lang="ts">
import { storeToRefs } from 'pinia'

import { useTenantStore } from '@/stores/tenant'

const tenantStore = useTenantStore()
const { activeTenant, activeTenantId, isLoading, tenants } = storeToRefs(tenantStore)

function handleChange(event: Event): void {
  const target = event.target

  if (target instanceof HTMLSelectElement && target.value) {
    tenantStore.selectTenant(target.value)
  }
}
</script>

<template>
  <div v-if="tenants.length > 0" class="tenant-selector">
    <span v-if="tenants.length === 1" class="tenant-selector__single">
      <span class="tenant-selector__label">Tenant ativo</span>
      <strong>{{ activeTenant?.nome }}</strong>
    </span>

    <label v-else class="tenant-selector__field">
      <span class="tenant-selector__label">Tenant ativo</span>
      <select
        :value="activeTenantId ?? ''"
        :disabled="isLoading"
        aria-label="Selecionar tenant ativo"
        @change="handleChange"
      >
        <option v-for="tenant in tenants" :key="tenant.id" :value="tenant.id">
          {{ tenant.nome }}
        </option>
      </select>
    </label>
  </div>
</template>
