<script setup lang="ts">
withDefaults(
  defineProps<{
    title: string
    message?: string
  }>(),
  {
    message: '',
  },
)
</script>

<template>
  <section class="empty-state" aria-live="polite">
    <span class="empty-state__icon" aria-hidden="true">◇</span>
    <h2>{{ title }}</h2>
    <p v-if="message">{{ message }}</p>
    <div v-if="$slots.actions" class="empty-state__actions">
      <slot name="actions" />
    </div>
  </section>
</template>

<style scoped>
.empty-state {
  display: grid;
  justify-items: center;
  padding: 3rem 1rem;
  color: #64748b;
  text-align: center;
}

.empty-state__icon {
  margin-bottom: 0.75rem;
  color: #94a3b8;
  font-size: 2rem;
}

.empty-state h2 {
  margin-bottom: 0.5rem;
  color: #334155;
  font-size: 1.125rem;
}

.empty-state p {
  max-width: 34rem;
  margin-bottom: 0;
}

.empty-state__actions {
  margin-top: 1.25rem;
}
</style>
