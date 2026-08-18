<script setup lang="ts">
import { computed, useId } from 'vue'

const PAGE_SIZES = [10, 20, 50, 100] as const

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    totalElements: number
    totalPages: number
    disabled?: boolean
    ariaLabel?: string
  }>(),
  {
    disabled: false,
    ariaLabel: 'Paginação',
  },
)

const emit = defineEmits<{
  pageChange: [page: number]
  sizeChange: [size: number]
}>()

const sizeSelectId = useId()
const isFirstPage = computed(() => props.page <= 0)
const isLastPage = computed(() => props.totalPages === 0 || props.page >= props.totalPages - 1)
const visiblePage = computed(() => (props.totalPages === 0 ? 1 : props.page + 1))
const visibleTotalPages = computed(() => Math.max(1, props.totalPages))
const rangeLabel = computed(() => {
  if (props.totalElements === 0) {
    return 'Nenhum registro'
  }

  const firstItem = props.page * props.size + 1
  const lastItem = Math.min((props.page + 1) * props.size, props.totalElements)
  return `${firstItem}–${lastItem} de ${props.totalElements}`
})

function changeSize(event: Event): void {
  const nextSize = Number((event.target as HTMLSelectElement).value)
  if (PAGE_SIZES.includes(nextSize as (typeof PAGE_SIZES)[number])) {
    emit('sizeChange', nextSize)
  }
}
</script>

<template>
  <nav class="pagination" :aria-label="ariaLabel">
    <p class="pagination__summary" aria-live="polite">{{ rangeLabel }}</p>

    <div class="pagination__size">
      <label :for="sizeSelectId">Itens por página</label>
      <select
        :id="sizeSelectId"
        :value="size"
        :disabled="disabled"
        aria-label="Itens por página"
        @change="changeSize"
      >
        <option v-for="option in PAGE_SIZES" :key="option" :value="option">
          {{ option }}
        </option>
      </select>
    </div>

    <div class="pagination__navigation">
      <button
        type="button"
        :disabled="disabled || isFirstPage"
        aria-label="Página anterior"
        @click="emit('pageChange', page - 1)"
      >
        Anterior
      </button>
      <span aria-current="page">Página {{ visiblePage }} de {{ visibleTotalPages }}</span>
      <button
        type="button"
        :disabled="disabled || isLastPage"
        aria-label="Próxima página"
        @click="emit('pageChange', page + 1)"
      >
        Próxima
      </button>
    </div>
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding-top: 1rem;
  color: #475569;
  font-size: 0.9rem;
}

.pagination__summary {
  margin: 0;
}

.pagination__size,
.pagination__navigation {
  display: flex;
  align-items: center;
  gap: 0.65rem;
}

select,
button {
  min-height: 2.5rem;
  border: 1px solid #d9e0eb;
  border-radius: 0.5rem;
  background: #fff;
}

select {
  padding: 0.35rem 2rem 0.35rem 0.65rem;
}

button {
  padding: 0.45rem 0.8rem;
  font-weight: 700;
  cursor: pointer;
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

@media (max-width: 42rem) {
  .pagination,
  .pagination__navigation {
    justify-content: center;
  }

  .pagination {
    flex-direction: column;
  }
}
</style>
