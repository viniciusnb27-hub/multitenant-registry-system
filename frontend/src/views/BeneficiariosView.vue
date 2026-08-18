<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'

import { deleteBeneficiario, listBeneficiarios } from '@/api/beneficiariosApi'
import AppAlert from '@/components/AppAlert.vue'
import LoadingIndicator from '@/components/LoadingIndicator.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import PaginationControls from '@/components/common/PaginationControls.vue'
import { useTenantStore } from '@/stores/tenant'
import type {
  Beneficiario,
  BeneficiarioSort,
  BeneficiarioSortField,
  SortDirection,
  StatusBeneficiario,
} from '@/types/beneficiario'
import { formatCpf } from '@/utils/cpf'
import { formatLocalDate } from '@/utils/date'
import { getApiErrorMessage, getApiProblem } from '@/utils/problem'

const tenantStore = useTenantStore()
const { activeTenant } = storeToRefs(tenantStore)
const route = useRoute()
const router = useRouter()

const beneficiaries = ref<Beneficiario[]>([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const totalPages = ref(0)
const isLoading = ref(false)
const isDeleting = ref(false)
const errorMessage = ref('')
const errorCorrelationId = ref('')
const successMessage = ref('')
const selectedForDeletion = ref<Beneficiario | null>(null)

const nomeInput = ref('')
const matriculaInput = ref('')
const appliedNome = ref('')
const appliedMatricula = ref('')
const statusFilter = ref<StatusBeneficiario | ''>('')
const sortField = ref<BeneficiarioSortField>('nome')
const sortDirection = ref<SortDirection>('asc')

let requestController: AbortController | undefined
let requestGeneration = 0
let deleteController: AbortController | undefined
let deleteGeneration = 0
let filterTimer: ReturnType<typeof setTimeout> | undefined
let skipNextTextWatch = false

const hasFilters = computed(
  () =>
    Boolean(appliedNome.value) || Boolean(appliedMatricula.value) || Boolean(statusFilter.value),
)

function clearPageData(): void {
  beneficiaries.value = []
  totalElements.value = 0
  totalPages.value = 0
}

function friendlyError(error: unknown): string {
  const problem = getApiProblem(error)

  switch (problem?.code) {
    case 'TENANT_REQUIRED':
      return 'Selecione um tenant antes de consultar Beneficiários.'
    case 'TENANT_ACCESS_DENIED':
      return 'Você não possui acesso ao tenant selecionado.'
    case 'BENEFICIARY_NOT_FOUND':
      return 'O Beneficiário não existe neste tenant.'
    case 'STALE_RESOURCE':
      return 'O Beneficiário foi alterado por outra pessoa. Recarregue os dados.'
    default:
      return getApiErrorMessage(error, 'Não foi possível carregar os Beneficiários.')
  }
}

async function loadBeneficiaries(): Promise<void> {
  if (!activeTenant.value) {
    clearPageData()
    return
  }

  requestController?.abort()
  const controller = new AbortController()
  requestController = controller
  const generation = ++requestGeneration
  const contextVersion = tenantStore.contextVersion
  isLoading.value = true
  errorMessage.value = ''
  errorCorrelationId.value = ''

  const sort: BeneficiarioSort = `${sortField.value},${sortDirection.value}`

  try {
    const response = await listBeneficiarios(
      {
        page: page.value,
        size: size.value,
        ...(appliedNome.value ? { nome: appliedNome.value } : {}),
        ...(statusFilter.value ? { status: statusFilter.value } : {}),
        ...(appliedMatricula.value ? { matricula: appliedMatricula.value } : {}),
        sort,
      },
      controller.signal,
    )

    if (generation !== requestGeneration || contextVersion !== tenantStore.contextVersion) {
      return
    }

    beneficiaries.value = response.content
    page.value = response.page
    size.value = response.size
    totalElements.value = response.totalElements
    totalPages.value = response.totalPages
  } catch (error: unknown) {
    if (
      generation !== requestGeneration ||
      contextVersion !== tenantStore.contextVersion ||
      controller.signal.aborted
    ) {
      return
    }

    clearPageData()
    const problem = getApiProblem(error)
    errorMessage.value = friendlyError(error)
    errorCorrelationId.value = problem?.correlationId ?? ''
  } finally {
    if (generation === requestGeneration && contextVersion === tenantStore.contextVersion) {
      isLoading.value = false
    }
  }
}

function resetPageAndLoad(): void {
  page.value = 0
  void loadBeneficiaries()
}

function applyTextFilters(): void {
  if (filterTimer) {
    clearTimeout(filterTimer)
    filterTimer = undefined
  }

  appliedNome.value = nomeInput.value.trim()
  appliedMatricula.value = matriculaInput.value.trim()
  resetPageAndLoad()
}

function scheduleTextFilters(): void {
  if (skipNextTextWatch) {
    skipNextTextWatch = false
    return
  }

  if (filterTimer) {
    clearTimeout(filterTimer)
  }
  filterTimer = setTimeout(applyTextFilters, 400)
}

function clearFilters(): void {
  if (filterTimer) {
    clearTimeout(filterTimer)
    filterTimer = undefined
  }
  skipNextTextWatch = true
  nomeInput.value = ''
  matriculaInput.value = ''
  appliedNome.value = ''
  appliedMatricula.value = ''
  statusFilter.value = ''
  resetPageAndLoad()
}

function changePage(nextPage: number): void {
  page.value = nextPage
  void loadBeneficiaries()
}

function changeSize(nextSize: number): void {
  size.value = nextSize
  resetPageAndLoad()
}

function openDeletion(item: Beneficiario): void {
  selectedForDeletion.value = item
  errorMessage.value = ''
  errorCorrelationId.value = ''
}

function closeDeletion(): void {
  if (!isDeleting.value) {
    selectedForDeletion.value = null
  }
}

async function confirmDeletion(): Promise<void> {
  const item = selectedForDeletion.value
  if (!item || isDeleting.value) {
    return
  }

  const contextVersion = tenantStore.contextVersion
  deleteController?.abort()
  const controller = new AbortController()
  deleteController = controller
  const generation = ++deleteGeneration
  isDeleting.value = true
  errorMessage.value = ''
  errorCorrelationId.value = ''

  try {
    await deleteBeneficiario(item.id, controller.signal)
    if (
      generation !== deleteGeneration ||
      contextVersion !== tenantStore.contextVersion ||
      controller.signal.aborted
    ) {
      return
    }

    selectedForDeletion.value = null
    successMessage.value = 'Beneficiário excluído.'
    if (beneficiaries.value.length === 1 && page.value > 0) {
      page.value -= 1
    }
    await loadBeneficiaries()
  } catch (error: unknown) {
    if (
      generation !== deleteGeneration ||
      contextVersion !== tenantStore.contextVersion ||
      controller.signal.aborted
    ) {
      return
    }

    selectedForDeletion.value = null
    const problem = getApiProblem(error)
    errorMessage.value = friendlyError(error)
    errorCorrelationId.value = problem?.correlationId ?? ''
  } finally {
    if (generation === deleteGeneration && contextVersion === tenantStore.contextVersion) {
      isDeleting.value = false
    }
  }
}

function readRouteFeedback(): void {
  if (route.query.success === 'created') {
    successMessage.value = 'Beneficiário cadastrado.'
  } else if (route.query.success === 'updated') {
    successMessage.value = 'Beneficiário atualizado.'
  } else if (route.query.feedback === 'not-found') {
    errorMessage.value = 'O Beneficiário não existe neste tenant.'
  } else if (route.query.feedback === 'tenant-changed') {
    successMessage.value = 'Tenant alterado. Os dados foram recarregados no novo contexto.'
  }

  if (route.query.success || route.query.feedback) {
    void router.replace({ name: 'beneficiarios' })
  }
}

watch([nomeInput, matriculaInput], scheduleTextFilters)
watch(
  () => tenantStore.contextVersion,
  () => {
    requestController?.abort()
    requestGeneration += 1
    deleteController?.abort()
    deleteGeneration += 1
    if (filterTimer) {
      clearTimeout(filterTimer)
      filterTimer = undefined
    }
    page.value = 0
    isLoading.value = Boolean(activeTenant.value)
    isDeleting.value = false
    selectedForDeletion.value = null
    errorMessage.value = ''
    errorCorrelationId.value = ''
    successMessage.value = ''
    clearPageData()
    void loadBeneficiaries()
  },
)

onMounted(() => {
  readRouteFeedback()
  void loadBeneficiaries()
})

onBeforeUnmount(() => {
  requestController?.abort()
  deleteController?.abort()
  if (filterTimer) {
    clearTimeout(filterTimer)
  }
})
</script>

<template>
  <section class="beneficiary-page" aria-labelledby="beneficiarios-title">
    <header class="beneficiary-page__heading">
      <div>
        <p class="eyebrow">Módulo por tenant</p>
        <h1 id="beneficiarios-title">Beneficiários — {{ activeTenant?.nome }}</h1>
        <p>Cadastros isolados no tenant ativo.</p>
      </div>
      <RouterLink class="beneficiary-page__primary" :to="{ name: 'beneficiario-novo' }">
        Novo Beneficiário
      </RouterLink>
    </header>

    <div class="beneficiary-page__tenant" role="status">
      <span>Tenant ativo</span>
      <strong>{{ activeTenant?.nome }}</strong>
    </div>

    <AppAlert
      v-if="successMessage"
      title="Operação concluída"
      :message="successMessage"
      variant="success"
    />
    <AppAlert
      v-if="errorMessage"
      title="Não foi possível concluir"
      :message="errorMessage"
      :correlation-id="errorCorrelationId"
      variant="error"
    />

    <form
      class="beneficiary-filters"
      aria-label="Filtros de Beneficiários"
      @submit.prevent="applyTextFilters"
    >
      <label>
        <span>Nome da Pessoa</span>
        <input v-model="nomeInput" type="search" placeholder="Ex.: João" />
      </label>
      <label>
        <span>Status</span>
        <select v-model="statusFilter" @change="resetPageAndLoad">
          <option value="">Todos</option>
          <option value="ATIVO">Ativo</option>
          <option value="INATIVO">Inativo</option>
        </select>
      </label>
      <label>
        <span>Matrícula</span>
        <input v-model="matriculaInput" type="search" placeholder="Ex.: ABC-123" />
      </label>
      <label>
        <span>Ordenar por</span>
        <select v-model="sortField" @change="resetPageAndLoad">
          <option value="nome">Nome</option>
          <option value="matricula">Matrícula</option>
          <option value="status">Status</option>
          <option value="dataAdesao">Data de adesão</option>
          <option value="createdAt">Data de cadastro</option>
        </select>
      </label>
      <label>
        <span>Direção</span>
        <select v-model="sortDirection" @change="resetPageAndLoad">
          <option value="asc">Crescente</option>
          <option value="desc">Decrescente</option>
        </select>
      </label>
      <button
        type="button"
        class="beneficiary-filters__clear"
        :disabled="!hasFilters"
        @click="clearFilters"
      >
        Limpar filtros
      </button>
    </form>

    <LoadingIndicator
      v-if="isLoading && beneficiaries.length === 0"
      label="Carregando Beneficiários…"
    />

    <EmptyState
      v-else-if="beneficiaries.length === 0"
      :title="
        hasFilters
          ? 'Nenhum resultado para os filtros informados.'
          : 'Nenhum Beneficiário encontrado neste tenant.'
      "
      message="Você pode ajustar os filtros ou cadastrar um novo Beneficiário."
    >
      <template #actions>
        <RouterLink class="beneficiary-page__primary" :to="{ name: 'beneficiario-novo' }">
          Novo Beneficiário
        </RouterLink>
      </template>
    </EmptyState>

    <div v-else class="beneficiary-table-wrap" :aria-busy="isLoading">
      <div v-if="isLoading" class="beneficiary-table-wrap__loading">
        <LoadingIndicator compact label="Atualizando lista…" />
      </div>
      <table>
        <caption class="sr-only">
          Beneficiários do tenant
          {{
            activeTenant?.nome
          }}
        </caption>
        <thead>
          <tr>
            <th scope="col">Pessoa</th>
            <th scope="col">CPF</th>
            <th scope="col">Matrícula</th>
            <th scope="col">Tipo</th>
            <th scope="col">Status</th>
            <th scope="col">Data de adesão</th>
            <th scope="col">Ações</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in beneficiaries" :key="item.id">
            <td>{{ item.pessoa.nome }}</td>
            <td>{{ formatCpf(item.pessoa.cpf) }}</td>
            <td>{{ item.matricula }}</td>
            <td>{{ item.tipo === 'TITULAR' ? 'Titular' : 'Dependente' }}</td>
            <td>
              <span class="status-badge" :class="`status-badge--${item.status.toLowerCase()}`">
                {{ item.status === 'ATIVO' ? 'Ativo' : 'Inativo' }}
              </span>
            </td>
            <td>{{ formatLocalDate(item.dataAdesao) }}</td>
            <td>
              <div class="beneficiary-table__actions">
                <RouterLink :to="{ name: 'beneficiario-editar', params: { id: item.id } }">
                  Editar
                </RouterLink>
                <button type="button" @click="openDeletion(item)">Excluir</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <PaginationControls
      v-if="beneficiaries.length > 0 || totalElements > 0"
      :page="page"
      :size="size"
      :total-elements="totalElements"
      :total-pages="totalPages"
      :disabled="isLoading"
      aria-label="Paginação de Beneficiários"
      @page-change="changePage"
      @size-change="changeSize"
    />

    <ConfirmDialog
      :open="selectedForDeletion !== null"
      title="Excluir Beneficiário"
      :message="`Deseja realmente excluir o Beneficiário ${selectedForDeletion?.pessoa.nome ?? ''} (${selectedForDeletion?.matricula ?? ''}) deste tenant?`"
      confirm-label="Excluir Beneficiário"
      :loading="isDeleting"
      @confirm="confirmDeletion"
      @cancel="closeDeletion"
    />
  </section>
</template>

<style scoped>
.beneficiary-page {
  display: grid;
  gap: 1.25rem;
}

.beneficiary-page__heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 1rem;
}

.beneficiary-page__heading h1,
.beneficiary-page__heading p {
  margin-top: 0;
}

.beneficiary-page__tenant {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.75rem 1rem;
  border-left: 4px solid #0f766e;
  border-radius: 0.45rem;
  background: #f0fdfa;
}

.beneficiary-page__tenant span {
  color: #475569;
  font-size: 0.875rem;
}

.beneficiary-page__primary {
  display: inline-flex;
  min-height: 2.75rem;
  align-items: center;
  justify-content: center;
  border-radius: 0.6rem;
  padding: 0.6rem 1rem;
  background: #0f766e;
  color: #fff;
  font-weight: 700;
  text-decoration: none;
}

.beneficiary-filters {
  display: grid;
  grid-template-columns: repeat(5, minmax(8rem, 1fr)) auto;
  align-items: end;
  gap: 0.75rem;
  padding: 1rem;
  border: 1px solid #e2e8f0;
  border-radius: 0.75rem;
  background: #fff;
}

.beneficiary-filters label {
  display: grid;
  gap: 0.35rem;
  min-width: 0;
  font-size: 0.875rem;
  font-weight: 700;
}

.beneficiary-filters input,
.beneficiary-filters select,
.beneficiary-filters__clear {
  box-sizing: border-box;
  min-height: 2.7rem;
  border: 1px solid #cbd5e1;
  border-radius: 0.55rem;
  padding: 0.55rem 0.65rem;
  background: #fff;
  color: inherit;
}

.beneficiary-filters__clear {
  font-weight: 700;
  cursor: pointer;
}

.beneficiary-filters__clear:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.beneficiary-table-wrap {
  position: relative;
  overflow-x: auto;
  border: 1px solid #e2e8f0;
  border-radius: 0.75rem;
  background: #fff;
}

.beneficiary-table-wrap__loading {
  position: absolute;
  z-index: 1;
  inset: 0 0 auto;
  display: flex;
  justify-content: center;
  padding: 0.45rem;
  background: rgb(255 255 255 / 88%);
}

table {
  width: 100%;
  min-width: 60rem;
  border-collapse: collapse;
}

th,
td {
  padding: 0.8rem;
  border-bottom: 1px solid #e2e8f0;
  text-align: left;
  vertical-align: middle;
}

th {
  background: #f8fafc;
  color: #334155;
  font-size: 0.8rem;
  letter-spacing: 0.025em;
  text-transform: uppercase;
}

.beneficiary-table__actions {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.beneficiary-table__actions a,
.beneficiary-table__actions button {
  border: 0;
  padding: 0;
  background: transparent;
  color: #0f766e;
  font: inherit;
  font-weight: 700;
  text-decoration: underline;
  cursor: pointer;
}

.beneficiary-table__actions button {
  color: #b91c1c;
}

.status-badge {
  display: inline-flex;
  border-radius: 999px;
  padding: 0.25rem 0.6rem;
  font-size: 0.8rem;
  font-weight: 800;
}

.status-badge--ativo {
  background: #dcfce7;
  color: #166534;
}

.status-badge--inativo {
  background: #e2e8f0;
  color: #334155;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@media (max-width: 72rem) {
  .beneficiary-filters {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 42rem) {
  .beneficiary-page__heading {
    flex-direction: column;
  }

  .beneficiary-page__primary {
    width: 100%;
  }

  .beneficiary-filters {
    grid-template-columns: 1fr;
  }
}
</style>
