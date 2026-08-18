<script setup lang="ts">
import { nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    open: boolean
    title: string
    message: string
    confirmLabel?: string
    cancelLabel?: string
    loading?: boolean
    danger?: boolean
  }>(),
  {
    confirmLabel: 'Confirmar',
    cancelLabel: 'Cancelar',
    loading: false,
    danger: true,
  },
)

const emit = defineEmits<{
  confirm: []
  cancel: []
}>()

const titleId = useId()
const messageId = useId()
const dialog = ref<HTMLElement | null>(null)
const cancelButton = ref<HTMLButtonElement | null>(null)
let previouslyFocusedElement: HTMLElement | null = null

function cancel(): void {
  if (!props.loading) {
    emit('cancel')
  }
}

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    event.preventDefault()
    cancel()
    return
  }

  if (event.key !== 'Tab' || !dialog.value) {
    return
  }

  const focusable = Array.from(
    dialog.value.querySelectorAll<HTMLElement>('button:not(:disabled), [href], [tabindex="0"]'),
  )
  if (focusable.length === 0) {
    event.preventDefault()
    return
  }

  const first = focusable[0]
  const last = focusable.at(-1)
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last?.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first?.focus()
  }
}

watch(
  () => props.open,
  async (open) => {
    if (open) {
      previouslyFocusedElement =
        document.activeElement instanceof HTMLElement ? document.activeElement : null
      await nextTick()
      cancelButton.value?.focus()
      return
    }

    previouslyFocusedElement?.focus()
    previouslyFocusedElement = null
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  previouslyFocusedElement?.focus()
})
</script>

<template>
  <div v-if="open" class="dialog-backdrop" @mousedown.self="cancel">
    <section
      ref="dialog"
      class="dialog"
      role="alertdialog"
      aria-modal="true"
      :aria-labelledby="titleId"
      :aria-describedby="messageId"
      @keydown="handleKeydown"
    >
      <h2 :id="titleId">{{ title }}</h2>
      <p :id="messageId">{{ message }}</p>

      <div class="dialog__actions">
        <button
          ref="cancelButton"
          type="button"
          class="dialog__button dialog__button--secondary"
          :disabled="loading"
          @click="cancel"
        >
          {{ cancelLabel }}
        </button>
        <button
          type="button"
          class="dialog__button"
          :class="danger ? 'dialog__button--danger' : 'dialog__button--primary'"
          :disabled="loading"
          @click="emit('confirm')"
        >
          {{ loading ? 'Processando…' : confirmLabel }}
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dialog-backdrop {
  position: fixed;
  z-index: 1000;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 1rem;
  background: rgb(15 23 42 / 60%);
}

.dialog {
  width: min(100%, 30rem);
  border-radius: 0.875rem;
  padding: 1.5rem;
  background: #fff;
  box-shadow: 0 24px 60px rgb(15 23 42 / 28%);
}

.dialog h2 {
  margin-bottom: 0.65rem;
  color: #172033;
  font-size: 1.25rem;
}

.dialog p {
  margin-bottom: 1.5rem;
  color: #475569;
  line-height: 1.55;
}

.dialog__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 0.75rem;
}

.dialog__button {
  min-height: 2.75rem;
  border: 1px solid transparent;
  border-radius: 0.625rem;
  padding: 0.65rem 1rem;
  font-weight: 700;
  cursor: pointer;
}

.dialog__button:disabled {
  cursor: wait;
  opacity: 0.68;
}

.dialog__button--secondary {
  border-color: #d9e0eb;
  background: #fff;
}

.dialog__button--danger {
  color: #fff;
  background: #b42318;
}

.dialog__button--primary {
  color: #fff;
  background: #155eef;
}
</style>
