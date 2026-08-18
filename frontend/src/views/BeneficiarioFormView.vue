<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'

import { createBeneficiario, getBeneficiario, updateBeneficiario } from '@/api/beneficiariosApi'
import AppAlert from '@/components/AppAlert.vue'
import LoadingIndicator from '@/components/LoadingIndicator.vue'
import BeneficiarioForm from '@/components/beneficiario/BeneficiarioForm.vue'
import { useTenantStore } from '@/stores/tenant'
import type { Beneficiario, BeneficiarioCreateRequest } from '@/types/beneficiario'
import { getApiErrorMessage, getApiProblem } from '@/utils/problem'

const tenantStore = useTenantStore()
const { activeTenant } = storeToRefs(tenantStore)
const route = useRoute()
const router = useRouter()

const beneficiary = ref<Beneficiario | null>(null)
const isLoading = ref(false)
const isSubmitting = ref(false)
const generalError = ref('')
const correlationId = ref('')
const fieldErrors = ref<Record<string, string>>({})
const hasStaleConflict = ref(false)
let loadController: AbortController | undefined
let loadGeneration = 0

const isEditing = computed(() => route.name === 'beneficiario-editar')
const beneficiaryId = computed(() => {
  const id = Number(route.params.id)
  return Number.isInteger(id) && id > 0 ? id : null
})
const title = computed(() => (isEditing.value ? 'Editar Beneficiário' : 'Novo Beneficiário'))

function clearMessages(): void {
  generalError.value = ''
  correlationId.value = ''
  fieldErrors.value = {}
  hasStaleConflict.value = false
}

async function loadBeneficiary(): Promise<void> {
  if (!isEditing.value) {
    return
  }
  if (beneficiaryId.value === null) {
    await router.replace({ name: 'beneficiarios', query: { feedback: 'not-found' } })
    return
  }

  loadController?.abort()
  const controller = new AbortController()
  loadController = controller
  const generation = ++loadGeneration
  const contextVersion = tenantStore.contextVersion
  isLoading.value = true
  clearMessages()

  try {
    const response = await getBeneficiario(beneficiaryId.value, controller.signal)
    if (
      generation === loadGeneration &&
      contextVersion === tenantStore.contextVersion &&
      !controller.signal.aborted
    ) {
      beneficiary.value = response
    }
  } catch (error: unknown) {
    if (
      generation !== loadGeneration ||
      contextVersion !== tenantStore.contextVersion ||
      controller.signal.aborted
    ) {
      return
    }

    const problem = getApiProblem(error)
    if (problem?.code === 'BENEFICIARY_NOT_FOUND') {
      await router.replace({ name: 'beneficiarios', query: { feedback: 'not-found' } })
      return
    }

    generalError.value = getApiErrorMessage(error, 'Não foi possível carregar o Beneficiário.')
    correlationId.value = problem?.correlationId ?? ''
  } finally {
    if (generation === loadGeneration && contextVersion === tenantStore.contextVersion) {
      isLoading.value = false
    }
  }
}

function applyProblem(error: unknown): void {
  const problem = getApiProblem(error)
  correlationId.value = problem?.correlationId ?? ''
  fieldErrors.value = problem?.fieldErrors ?? {}

  switch (problem?.code) {
    case 'VALIDATION_ERROR':
      generalError.value = 'Revise os campos indicados e tente novamente.'
      break
    case 'MATRICULA_ALREADY_EXISTS':
      generalError.value = 'Já existe um Beneficiário com esta matrícula no tenant atual.'
      break
    case 'PERSON_NOT_FOUND':
      generalError.value = 'A Pessoa selecionada não existe mais. Escolha outra Pessoa.'
      fieldErrors.value = { ...fieldErrors.value, pessoaId: 'Selecione uma Pessoa existente.' }
      break
    case 'STALE_RESOURCE':
      hasStaleConflict.value = true
      generalError.value =
        'Este Beneficiário foi alterado por outra pessoa. Recarregue antes de tentar novamente.'
      break
    case 'TENANT_REQUIRED':
      generalError.value = 'Selecione um tenant antes de salvar o Beneficiário.'
      break
    case 'TENANT_ACCESS_DENIED':
      generalError.value = 'Você não possui acesso ao tenant selecionado.'
      break
    default:
      generalError.value = getApiErrorMessage(
        error,
        'Não foi possível salvar o Beneficiário. Tente novamente.',
      )
  }
}

async function submit(value: BeneficiarioCreateRequest): Promise<void> {
  if (isSubmitting.value || (isEditing.value && !beneficiary.value)) {
    return
  }

  const contextVersion = tenantStore.contextVersion
  isSubmitting.value = true
  clearMessages()

  try {
    if (isEditing.value && beneficiary.value && beneficiaryId.value !== null) {
      await updateBeneficiario(beneficiaryId.value, {
        ...value,
        version: beneficiary.value.version,
      })
      if (contextVersion === tenantStore.contextVersion) {
        await router.push({ name: 'beneficiarios', query: { success: 'updated' } })
      }
    } else {
      await createBeneficiario(value)
      if (contextVersion === tenantStore.contextVersion) {
        await router.push({ name: 'beneficiarios', query: { success: 'created' } })
      }
    }
  } catch (error: unknown) {
    if (contextVersion !== tenantStore.contextVersion) {
      return
    }

    const problem = getApiProblem(error)
    if (problem?.code === 'BENEFICIARY_NOT_FOUND') {
      await router.replace({ name: 'beneficiarios', query: { feedback: 'not-found' } })
      return
    }
    applyProblem(error)
  } finally {
    isSubmitting.value = false
  }
}

function clearFieldError(field: string): void {
  if (!(field in fieldErrors.value)) {
    return
  }

  const nextErrors = { ...fieldErrors.value }
  delete nextErrors[field]
  fieldErrors.value = nextErrors
}

function cancel(): void {
  void router.push({ name: 'beneficiarios' })
}

function reload(): void {
  beneficiary.value = null
  void loadBeneficiary()
}

watch(
  () => tenantStore.contextVersion,
  () => {
    loadController?.abort()
    loadGeneration += 1
    beneficiary.value = null
    clearMessages()
    void router.replace({ name: 'beneficiarios', query: { feedback: 'tenant-changed' } })
  },
)

onMounted(() => void loadBeneficiary())
onBeforeUnmount(() => loadController?.abort())
</script>

<template>
  <section class="beneficiary-form-page" :aria-labelledby="'beneficiary-form-title'">
    <header class="beneficiary-form-page__heading">
      <div>
        <p class="eyebrow">Módulo por tenant</p>
        <h1 id="beneficiary-form-title">{{ title }}</h1>
        <p>
          Tenant ativo: <strong>{{ activeTenant?.nome }}</strong>
        </p>
      </div>
      <RouterLink :to="{ name: 'beneficiarios' }">Voltar para a listagem</RouterLink>
    </header>

    <div class="beneficiary-form-page__tenant" role="status">
      Este cadastro será salvo exclusivamente em <strong>{{ activeTenant?.nome }}</strong
      >.
    </div>

    <AppAlert
      v-if="generalError"
      title="Não foi possível concluir"
      :message="generalError"
      :correlation-id="correlationId"
      variant="error"
    >
      <button v-if="hasStaleConflict" type="button" class="reload-button" @click="reload">
        Recarregar dados
      </button>
    </AppAlert>

    <LoadingIndicator v-if="isLoading" label="Carregando Beneficiário…" />

    <article v-else-if="!isEditing || beneficiary" class="beneficiary-form-page__panel">
      <BeneficiarioForm
        :initial-value="beneficiary"
        :submitting="isSubmitting"
        :field-errors="fieldErrors"
        :submit-label="isEditing ? 'Atualizar Beneficiário' : 'Cadastrar Beneficiário'"
        @submit="submit"
        @cancel="cancel"
        @clear-field-error="clearFieldError"
      />
    </article>
  </section>
</template>

<style scoped>
.beneficiary-form-page {
  display: grid;
  gap: 1.25rem;
}

.beneficiary-form-page__heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 1rem;
}

.beneficiary-form-page__heading h1,
.beneficiary-form-page__heading p {
  margin-top: 0;
}

.beneficiary-form-page__heading a {
  color: #0f766e;
  font-weight: 700;
}

.beneficiary-form-page__tenant {
  padding: 0.8rem 1rem;
  border-left: 4px solid #0f766e;
  border-radius: 0.45rem;
  background: #f0fdfa;
}

.beneficiary-form-page__panel {
  padding: clamp(1rem, 3vw, 1.5rem);
  border: 1px solid #e2e8f0;
  border-radius: 0.8rem;
  background: #fff;
}

.reload-button {
  min-height: 2.4rem;
  margin-top: 0.75rem;
  border: 1px solid currentcolor;
  border-radius: 0.5rem;
  padding: 0.45rem 0.75rem;
  background: transparent;
  color: inherit;
  font-weight: 700;
  cursor: pointer;
}

@media (max-width: 42rem) {
  .beneficiary-form-page__heading {
    flex-direction: column;
  }
}
</style>
