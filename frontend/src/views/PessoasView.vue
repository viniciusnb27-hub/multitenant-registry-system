<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { deletePessoa, listPessoas } from '../api/pessoasApi'
import AppAlert from '../components/AppAlert.vue'
import LoadingIndicator from '../components/LoadingIndicator.vue'
import ConfirmDialog from '../components/common/ConfirmDialog.vue'
import EmptyState from '../components/common/EmptyState.vue'
import PaginationControls from '../components/common/PaginationControls.vue'
import { useAuthStore } from '../stores/auth'
import type { PageResponse } from '../types/common'
import type { Pessoa, PessoaSortField, SortDirection } from '../types/pessoa'
import type { ApiProblemDetail } from '../types/problem'
import { formatCpf, normalizeCpf } from '../utils/cpf'
import { formatLocalDate } from '../utils/date'
import { getApiErrorMessage, getApiProblem } from '../utils/problem'

const FILTER_DEBOUNCE_MS = 400

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const filters = reactive({ nome: '', cpf: '' })
const page = ref(0)
const size = ref(20)
const sortField = ref<PessoaSortField>('nome')
const sortDirection = ref<SortDirection>('asc')
const result = ref<PageResponse<Pessoa>>({
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
  first: true,
  last: true,
})
const loading = ref(false)
const problem = ref<ApiProblemDetail | null>(null)
const errorMessage = ref('')
const successMessage = ref('')
const deleteTarget = ref<Pessoa | null>(null)
const deleting = ref(false)

let filterTimer: ReturnType<typeof setTimeout> | undefined
let requestController: AbortController | null = null
let requestGeneration = 0

const hasFilters = computed(() => Boolean(filters.nome.trim() || normalizeCpf(filters.cpf)))
const emptyTitle = computed(() =>
  hasFilters.value ? 'Nenhum resultado para os filtros informados.' : 'Nenhuma pessoa encontrada.',
)

function readSuccessMessage(): void {
  const messageByCode: Record<string, string> = {
    created: 'Pessoa cadastrada.',
    updated: 'Pessoa atualizada.',
  }
  const successCode = typeof route.query.success === 'string' ? route.query.success : ''
  successMessage.value = messageByCode[successCode] ?? ''
  if (successCode) {
    void router.replace({ name: 'pessoas', query: {} })
  }
}

async function loadPessoas(): Promise<void> {
  requestController?.abort()
  requestController = new AbortController()
  const controller = requestController
  const generation = ++requestGeneration

  loading.value = true
  problem.value = null
  errorMessage.value = ''

  try {
    const nome = filters.nome.trim()
    const cpf = normalizeCpf(filters.cpf)
    const response = await listPessoas(
      {
        page: page.value,
        size: size.value,
        ...(nome ? { nome } : {}),
        ...(cpf ? { cpf } : {}),
        sort: `${sortField.value},${sortDirection.value}`,
      },
      controller.signal,
    )

    if (generation === requestGeneration) {
      result.value = response
    }
  } catch (error: unknown) {
    if (controller.signal.aborted || generation !== requestGeneration) {
      return
    }
    problem.value = getApiProblem(error)
    errorMessage.value = getApiErrorMessage(error, 'Não foi possível carregar as Pessoas.')
  } finally {
    if (generation === requestGeneration) {
      loading.value = false
    }
  }
}

function scheduleFilter(): void {
  clearTimeout(filterTimer)
  filterTimer = setTimeout(() => {
    page.value = 0
    void loadPessoas()
  }, FILTER_DEBOUNCE_MS)
}

function handleCpfFilter(event: Event): void {
  const input = event.target as HTMLInputElement
  filters.cpf = formatCpf(input.value)
  input.value = filters.cpf
}

function clearFilters(): void {
  filters.nome = ''
  filters.cpf = ''
}

function changePage(nextPage: number): void {
  page.value = nextPage
  void loadPessoas()
}

function changeSize(nextSize: number): void {
  size.value = nextSize
  page.value = 0
  void loadPessoas()
}

function changeSort(): void {
  page.value = 0
  void loadPessoas()
}

function requestDelete(pessoaItem: Pessoa): void {
  deleteTarget.value = pessoaItem
  problem.value = null
  errorMessage.value = ''
}

function cancelDelete(): void {
  if (!deleting.value) {
    deleteTarget.value = null
  }
}

async function confirmDelete(): Promise<void> {
  const pessoaItem = deleteTarget.value
  if (!pessoaItem || deleting.value || !authStore.isGlobalAdmin) {
    return
  }

  deleting.value = true
  problem.value = null
  errorMessage.value = ''

  try {
    await deletePessoa(pessoaItem.id)
    deleteTarget.value = null
    successMessage.value = 'Pessoa excluída.'

    if (result.value.content.length === 1 && page.value > 0) {
      page.value -= 1
    }
    await loadPessoas()
  } catch (error: unknown) {
    problem.value = getApiProblem(error)
    errorMessage.value =
      problem.value?.code === 'PERSON_IN_USE'
        ? 'Esta Pessoa possui Beneficiários vinculados e não pode ser excluída.'
        : getApiErrorMessage(error, 'Não foi possível excluir a Pessoa.')
    deleteTarget.value = null
  } finally {
    deleting.value = false
  }
}

watch(() => [filters.nome, filters.cpf], scheduleFilter)

onMounted(() => {
  readSuccessMessage()
  void loadPessoas()
})

onBeforeUnmount(() => {
  clearTimeout(filterTimer)
  requestController?.abort()
})
</script>

<template>
  <section class="page-stack" aria-labelledby="pessoas-title">
    <header class="page-heading">
      <div>
        <p class="eyebrow">Módulo global</p>
        <h1 id="pessoas-title">Cadastro global de Pessoas</h1>
        <p>Consulte as Pessoas compartilhadas com segurança entre os tenants.</p>
      </div>
      <div class="page-heading__actions">
        <span class="scope-badge">Escopo global</span>
        <RouterLink
          v-if="authStore.isGlobalAdmin"
          class="button button--primary"
          :to="{ name: 'pessoa-nova' }"
        >
          Nova Pessoa
        </RouterLink>
      </div>
    </header>

    <AppAlert v-if="successMessage" variant="success" :message="successMessage" />
    <AppAlert
      v-if="errorMessage"
      variant="error"
      title="Não foi possível concluir a operação"
      :message="errorMessage"
      :correlation-id="problem?.correlationId"
    />

    <section class="filter-panel" aria-labelledby="pessoas-filtros-title">
      <div class="section-heading section-heading--compact">
        <div>
          <h2 id="pessoas-filtros-title">Filtros</h2>
          <p>Refine a busca por nome ou CPF.</p>
        </div>
        <button
          class="button button--secondary button--compact"
          type="button"
          :disabled="!hasFilters || loading"
          @click="clearFilters"
        >
          Limpar filtros
        </button>
      </div>

      <div class="filter-grid">
        <div class="form-field">
          <label for="pessoas-filtro-nome">Nome</label>
          <input
            id="pessoas-filtro-nome"
            v-model="filters.nome"
            type="search"
            placeholder="Buscar por nome"
          />
        </div>

        <div class="form-field">
          <label for="pessoas-filtro-cpf">CPF</label>
          <input
            id="pessoas-filtro-cpf"
            type="search"
            inputmode="numeric"
            maxlength="14"
            placeholder="000.000.000-00"
            :value="filters.cpf"
            @input="handleCpfFilter"
          />
        </div>

        <div class="form-field">
          <label for="pessoas-sort-field">Ordenar por</label>
          <select id="pessoas-sort-field" v-model="sortField" @change="changeSort">
            <option value="nome">Nome</option>
            <option value="cpf">CPF</option>
            <option value="createdAt">Data de cadastro</option>
          </select>
        </div>

        <div class="form-field">
          <label for="pessoas-sort-direction">Direção</label>
          <select id="pessoas-sort-direction" v-model="sortDirection" @change="changeSort">
            <option value="asc">Crescente</option>
            <option value="desc">Decrescente</option>
          </select>
        </div>
      </div>
    </section>

    <section class="table-panel" aria-labelledby="pessoas-resultados-title">
      <div class="section-heading section-heading--compact">
        <div>
          <h2 id="pessoas-resultados-title">Pessoas</h2>
          <p>{{ result.totalElements }} registro(s) encontrado(s).</p>
        </div>
      </div>

      <LoadingIndicator v-if="loading" label="Carregando Pessoas" />

      <EmptyState
        v-else-if="result.content.length === 0"
        :title="emptyTitle"
        message="Ajuste os filtros ou cadastre uma nova Pessoa, se possuir permissão."
      />

      <template v-else>
        <div class="table-scroll">
          <table class="resource-table">
            <thead>
              <tr>
                <th scope="col">Nome</th>
                <th scope="col">CPF</th>
                <th scope="col">Nascimento</th>
                <th scope="col">Email</th>
                <th v-if="authStore.isGlobalAdmin" scope="col" class="resource-table__actions">
                  Ações
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="pessoaItem in result.content" :key="pessoaItem.id">
                <td data-label="Nome">{{ pessoaItem.nome }}</td>
                <td data-label="CPF">{{ formatCpf(pessoaItem.cpf) }}</td>
                <td data-label="Nascimento">{{ formatLocalDate(pessoaItem.dataNascimento) }}</td>
                <td data-label="Email">{{ pessoaItem.email || 'Não informado' }}</td>
                <td
                  v-if="authStore.isGlobalAdmin"
                  class="resource-table__actions"
                  data-label="Ações"
                >
                  <div class="row-actions">
                    <RouterLink
                      class="button button--secondary button--compact"
                      :to="{ name: 'pessoa-editar', params: { id: pessoaItem.id } }"
                    >
                      Editar
                    </RouterLink>
                    <button
                      class="button button--danger button--compact"
                      type="button"
                      @click="requestDelete(pessoaItem)"
                    >
                      Excluir
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <PaginationControls
          :page="result.page"
          :size="result.size"
          :total-elements="result.totalElements"
          :total-pages="result.totalPages"
          :disabled="loading"
          aria-label="Paginação de Pessoas"
          @page-change="changePage"
          @size-change="changeSize"
        />
      </template>
    </section>

    <ConfirmDialog
      :open="Boolean(deleteTarget)"
      title="Excluir Pessoa"
      :message="`Deseja realmente excluir ${deleteTarget?.nome ?? 'esta Pessoa'}?`"
      confirm-label="Excluir Pessoa"
      :loading="deleting"
      danger
      @confirm="confirmDelete"
      @cancel="cancelDelete"
    />
  </section>
</template>
