<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import { listPessoas } from '@/api/pessoasApi'
import LoadingIndicator from '@/components/LoadingIndicator.vue'
import type { BeneficiarioPessoa } from '@/types/beneficiario'
import type { Pessoa } from '@/types/pessoa'
import { formatCpf, normalizeCpf } from '@/utils/cpf'
import { getApiErrorMessage } from '@/utils/problem'

const props = withDefaults(
  defineProps<{
    modelValue: number | null
    selectedPerson?: BeneficiarioPessoa | null
    disabled?: boolean
  }>(),
  {
    selectedPerson: null,
    disabled: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: number | null]
  select: [value: BeneficiarioPessoa | null]
}>()

const query = ref('')
const results = ref<Pessoa[]>([])
const page = ref(0)
const totalPages = ref(0)
const isSearching = ref(false)
const searchError = ref('')
let debounceTimer: ReturnType<typeof setTimeout> | undefined
let requestController: AbortController | undefined
let requestGeneration = 0

const normalizedQuery = computed(() => query.value.trim())
const canSearch = computed(() => normalizedQuery.value.length >= 2)

function searchParams(): { nome?: string; cpf?: string } {
  const value = normalizedQuery.value
  const looksLikeCpf = /^[\d.\-\s]+$/u.test(value) && normalizeCpf(value).length > 0
  return looksLikeCpf ? { cpf: value } : { nome: value }
}

function clearResults(): void {
  requestController?.abort()
  requestController = undefined
  requestGeneration += 1
  results.value = []
  totalPages.value = 0
  isSearching.value = false
  searchError.value = ''
}

async function search(): Promise<void> {
  if (!canSearch.value || props.disabled) {
    clearResults()
    return
  }

  requestController?.abort()
  const controller = new AbortController()
  requestController = controller
  const generation = ++requestGeneration
  isSearching.value = true
  searchError.value = ''

  try {
    const response = await listPessoas(
      {
        page: page.value,
        size: 10,
        sort: 'nome,asc',
        ...searchParams(),
      },
      controller.signal,
    )

    if (generation !== requestGeneration) {
      return
    }

    results.value = response.content
    totalPages.value = response.totalPages
  } catch (error: unknown) {
    if (generation === requestGeneration && !controller.signal.aborted) {
      results.value = []
      totalPages.value = 0
      searchError.value = getApiErrorMessage(
        error,
        'Não foi possível buscar Pessoas. Tente novamente.',
      )
    }
  } finally {
    if (generation === requestGeneration) {
      isSearching.value = false
    }
  }
}

function scheduleSearch(): void {
  if (debounceTimer) {
    clearTimeout(debounceTimer)
    debounceTimer = undefined
  }

  page.value = 0
  clearResults()
  if (!canSearch.value) {
    return
  }

  isSearching.value = true
  debounceTimer = setTimeout(() => void search(), 400)
}

function changePage(nextPage: number): void {
  if (nextPage < 0 || nextPage >= totalPages.value || nextPage === page.value) {
    return
  }

  page.value = nextPage
  void search()
}

function selectPerson(person: Pessoa): void {
  const selected = { id: person.id, nome: person.nome, cpf: person.cpf }
  emit('update:modelValue', person.id)
  emit('select', selected)
}

function clearSelection(): void {
  query.value = ''
  page.value = 0
  clearResults()
  emit('update:modelValue', null)
  emit('select', null)
}

watch(query, scheduleSearch)

onBeforeUnmount(() => {
  if (debounceTimer) {
    clearTimeout(debounceTimer)
  }
  requestController?.abort()
})
</script>

<template>
  <div class="person-lookup">
    <div v-if="modelValue && selectedPerson" class="person-lookup__selection" role="status">
      <span>
        <strong>{{ selectedPerson.nome }}</strong>
        <small>{{ formatCpf(selectedPerson.cpf) }}</small>
      </span>
      <button
        type="button"
        class="person-lookup__clear"
        :disabled="disabled"
        aria-label="Trocar Pessoa selecionada"
        @click="clearSelection"
      >
        Trocar
      </button>
    </div>

    <div v-else>
      <label for="beneficiario-pessoa-search">Buscar Pessoa por nome ou CPF</label>
      <input
        id="beneficiario-pessoa-search"
        v-model="query"
        type="search"
        autocomplete="off"
        :disabled="disabled"
        aria-describedby="beneficiario-pessoa-search-hint"
        placeholder="Digite ao menos 2 caracteres"
      />
      <small id="beneficiario-pessoa-search-hint" class="person-lookup__hint">
        A busca consulta Pessoas globais em páginas de 10 resultados.
      </small>

      <LoadingIndicator v-if="isSearching" compact label="Buscando Pessoas…" />
      <p v-else-if="searchError" class="person-lookup__error" role="alert">{{ searchError }}</p>
      <p v-else-if="canSearch && results.length === 0" class="person-lookup__empty">
        Nenhuma Pessoa encontrada.
      </p>

      <ul v-if="results.length > 0" class="person-lookup__results" aria-label="Pessoas encontradas">
        <li v-for="person in results" :key="person.id">
          <button type="button" :disabled="disabled" @click="selectPerson(person)">
            <strong>{{ person.nome }}</strong>
            <span>{{ formatCpf(person.cpf) }}</span>
          </button>
        </li>
      </ul>

      <nav
        v-if="totalPages > 1"
        class="person-lookup__pagination"
        aria-label="Paginação da busca de Pessoas"
      >
        <button
          type="button"
          :disabled="disabled || isSearching || page === 0"
          @click="changePage(page - 1)"
        >
          Anterior
        </button>
        <span>Página {{ page + 1 }} de {{ totalPages }}</span>
        <button
          type="button"
          :disabled="disabled || isSearching || page + 1 >= totalPages"
          @click="changePage(page + 1)"
        >
          Próxima
        </button>
      </nav>
    </div>
  </div>
</template>

<style scoped>
.person-lookup {
  display: grid;
  gap: 0.5rem;
}

.person-lookup label {
  display: block;
  margin-bottom: 0.4rem;
  font-weight: 700;
}

.person-lookup input {
  box-sizing: border-box;
  width: 100%;
  min-height: 2.75rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--color-border, #cbd5e1);
  border-radius: 0.6rem;
  background: var(--color-surface, #fff);
  color: inherit;
}

.person-lookup__selection {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.8rem;
  border: 1px solid #86efac;
  border-radius: 0.65rem;
  background: #f0fdf4;
}

.person-lookup__selection span {
  display: grid;
  gap: 0.15rem;
}

.person-lookup__selection small,
.person-lookup__hint,
.person-lookup__empty {
  color: var(--color-text-muted, #475569);
}

.person-lookup__hint {
  display: block;
  margin-top: 0.35rem;
}

.person-lookup__clear,
.person-lookup__pagination button {
  min-height: 2.25rem;
  padding: 0.4rem 0.65rem;
  border: 1px solid var(--color-border, #cbd5e1);
  border-radius: 0.5rem;
  background: #fff;
  color: inherit;
  cursor: pointer;
}

.person-lookup__results {
  display: grid;
  gap: 0.4rem;
  max-height: 15rem;
  margin: 0.6rem 0 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.person-lookup__results button {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.7rem;
  border: 1px solid var(--color-border, #cbd5e1);
  border-radius: 0.55rem;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.person-lookup__results button:hover,
.person-lookup__results button:focus-visible {
  border-color: var(--color-primary, #0f766e);
  background: #f0fdfa;
}

.person-lookup__pagination {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  margin-top: 0.65rem;
  font-size: 0.875rem;
}

.person-lookup__error {
  color: #b91c1c;
}

button:disabled,
input:disabled {
  cursor: not-allowed;
  opacity: 0.65;
}
</style>
