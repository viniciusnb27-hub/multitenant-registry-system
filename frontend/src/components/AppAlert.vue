<script setup lang="ts">
import { computed } from 'vue'

type AlertVariant = 'error' | 'info' | 'success' | 'warning'

const props = withDefaults(
  defineProps<{
    message?: string
    title?: string
    variant?: AlertVariant
    correlationId?: string
  }>(),
  {
    message: '',
    title: '',
    variant: 'info',
    correlationId: '',
  },
)

const role = computed(() =>
  props.variant === 'error' || props.variant === 'warning' ? 'alert' : 'status',
)
</script>

<template>
  <div class="app-alert" :class="`app-alert--${variant}`" :role="role" aria-live="polite">
    <div class="app-alert__icon" aria-hidden="true">
      {{ variant === 'error' ? '!' : variant === 'success' ? '✓' : 'i' }}
    </div>
    <div class="app-alert__content">
      <strong v-if="title" class="app-alert__title">{{ title }}</strong>
      <p v-if="message" class="app-alert__message">{{ message }}</p>
      <slot />
      <small v-if="correlationId" class="app-alert__correlation">
        Código de atendimento: {{ correlationId }}
      </small>
    </div>
  </div>
</template>
