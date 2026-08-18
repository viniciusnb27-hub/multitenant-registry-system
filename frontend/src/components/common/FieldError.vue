<script setup lang="ts">
withDefaults(
  defineProps<{
    message?: string
    id?: string
  }>(),
  {
    message: '',
    id: undefined,
  },
)
</script>

<template>
  <p v-if="message" :id="id" class="field-error" role="alert">{{ message }}</p>
</template>

<style scoped>
.field-error {
  margin: 0.35rem 0 0;
  color: #b42318;
  font-size: 0.875rem;
  line-height: 1.35;
}
</style>
