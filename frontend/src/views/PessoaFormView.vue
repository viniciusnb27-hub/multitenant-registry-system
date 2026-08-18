<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppAlert from '../components/AppAlert.vue'
import LoadingIndicator from '../components/LoadingIndicator.vue'
import PessoaForm from '../components/pessoa/PessoaForm.vue'
import { createPessoa, getPessoa, updatePessoa } from '../api/pessoasApi'
import { useAuthStore } from '../stores/auth'
import type { ApiProblemDetail } from '../types/problem'
import type { Pessoa, PessoaCreateRequest } from '../types/pessoa'
import { getApiErrorMessage, getApiProblem } from '../utils/problem'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const pessoa = ref<Pessoa | null>(null)
const loading = ref(false)
const saving = ref(false)
const problem = ref<ApiProblemDetail | null>(null)
const errorMessage = ref('')
const isStale = ref(false)
let loadController: AbortController | null = null

const isEditing = computed(() => route.name === 'pessoa-editar')
const pessoaId = computed(() => Number(route.params.id))
const title = computed(() => (isEditing.value ? 'Editar Pessoa' : 'Nova Pessoa'))
const submitLabel = computed(() => (isEditing.value ? 'Atualizar Pessoa' : 'Cadastrar Pessoa'))

function clearError(): void {
  problem.value = null
  errorMessage.value = ''
  isStale.value = false
}

async function loadPessoa(): Promise<void> {
  if (!isEditing.value) {
    return
  }

  if (!Number.isInteger(pessoaId.value) || pessoaId.value <= 0) {
    await router.replace({ name: 'pessoas' })
    return
  }

  loadController?.abort()
  const controller = new AbortController()
  loadController = controller
  loading.value = true
  clearError()
  pessoa.value = null

  try {
    pessoa.value = await getPessoa(pessoaId.value, controller.signal)
  } catch (error: unknown) {
    if (controller.signal.aborted) {
      return
    }
    problem.value = getApiProblem(error)
    errorMessage.value = getApiErrorMessage(error, 'Não foi possível carregar a Pessoa.')
  } finally {
    if (!controller.signal.aborted) {
      loading.value = false
    }
  }
}

async function submit(request: PessoaCreateRequest): Promise<void> {
  if (saving.value || !authStore.isGlobalAdmin) {
    return
  }

  saving.value = true
  clearError()

  try {
    if (isEditing.value) {
      if (!pessoa.value) {
        return
      }
      await updatePessoa(pessoa.value.id, { ...request, version: pessoa.value.version })
      await router.push({ name: 'pessoas', query: { success: 'updated' } })
    } else {
      await createPessoa(request)
      await router.push({ name: 'pessoas', query: { success: 'created' } })
    }
  } catch (error: unknown) {
    problem.value = getApiProblem(error)
    isStale.value = problem.value?.code === 'STALE_RESOURCE'
    errorMessage.value = isStale.value
      ? 'Este registro foi alterado por outra pessoa. Recarregue os dados antes de tentar novamente.'
      : getApiErrorMessage(error)
  } finally {
    saving.value = false
  }
}

function clearFieldError(field: string): void {
  const currentProblem = problem.value
  if (!currentProblem?.fieldErrors?.[field]) {
    return
  }
  const fieldErrors = { ...currentProblem.fieldErrors }
  delete fieldErrors[field]
  problem.value = { ...currentProblem, fieldErrors }
}

async function cancel(): Promise<void> {
  await router.push({ name: 'pessoas' })
}

onMounted(() => {
  if (!authStore.isGlobalAdmin) {
    void router.replace({ name: 'pessoas' })
    return
  }
  void loadPessoa()
})

onBeforeUnmount(() => loadController?.abort())
</script>

<template>
  <section class="page-stack" :aria-labelledby="'pessoa-form-title'">
    <header class="page-heading">
      <div>
        <p class="eyebrow">Módulo global</p>
        <h1 id="pessoa-form-title">{{ title }}</h1>
        <p>
          {{
            isEditing
              ? 'Atualize os dados globais da Pessoa.'
              : 'Cadastre uma nova Pessoa para uso nos tenants autorizados.'
          }}
        </p>
      </div>
      <span class="scope-badge">Escopo global</span>
    </header>

    <LoadingIndicator v-if="loading" label="Carregando Pessoa" />

    <div v-else class="form-panel">
      <AppAlert
        v-if="errorMessage"
        variant="error"
        title="Não foi possível salvar"
        :message="errorMessage"
        :correlation-id="problem?.correlationId"
      >
        <button
          v-if="isStale"
          class="button button--secondary button--compact alert-action"
          type="button"
          @click="loadPessoa"
        >
          Recarregar dados
        </button>
      </AppAlert>

      <PessoaForm
        v-if="!isEditing || pessoa"
        :pessoa="pessoa"
        :submitting="saving"
        :field-errors="problem?.fieldErrors"
        :submit-label="submitLabel"
        @submit="submit"
        @cancel="cancel"
        @clear-field-error="clearFieldError"
      />

      <div v-else class="resource-form__actions">
        <button class="button button--secondary" type="button" @click="cancel">
          Voltar para Pessoas
        </button>
      </div>
    </div>
  </section>
</template>
