<script setup lang="ts">
withDefaults(
  defineProps<{
    label?: string
    compact?: boolean
  }>(),
  {
    label: 'Carregando…',
    compact: false,
  },
)
</script>

<template>
  <div class="loading-indicator" :class="{ 'loading-indicator--compact': compact }" role="status">
    <span class="loading-indicator__spinner" aria-hidden="true" />
    <span>{{ label }}</span>
  </div>
</template>
