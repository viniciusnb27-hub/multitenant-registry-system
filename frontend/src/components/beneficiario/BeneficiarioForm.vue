<script setup lang="ts">
import { reactive, ref, watch } from 'vue'

import FieldError from '@/components/common/FieldError.vue'
import type {
  Beneficiario,
  BeneficiarioCreateRequest,
  BeneficiarioPessoa,
  StatusBeneficiario,
  TipoBeneficiario,
} from '@/types/beneficiario'
import { isFutureLocalDate, todayLocalDate } from '@/utils/date'
import PessoaLookup from './PessoaLookup.vue'

const props = withDefaults(
  defineProps<{
    initialValue?: Beneficiario | null
    submitting?: boolean
    fieldErrors?: Record<string, string>
    submitLabel?: string
  }>(),
  {
    initialValue: null,
    submitting: false,
    fieldErrors: () => ({}),
    submitLabel: 'Salvar Beneficiário',
  },
)

const emit = defineEmits<{
  submit: [value: BeneficiarioCreateRequest]
  cancel: []
  'clear-field-error': [field: string]
}>()

interface FormState {
  pessoaId: number | null
  matricula: string
  tipo: TipoBeneficiario
  status: StatusBeneficiario
  dataAdesao: string
}

const form = reactive<FormState>({
  pessoaId: null,
  matricula: '',
  tipo: 'TITULAR',
  status: 'ATIVO',
  dataAdesao: '',
})
const selectedPerson = ref<BeneficiarioPessoa | null>(null)
const localErrors = reactive<Record<string, string>>({})
const maxDate = todayLocalDate()

function applyInitialValue(value: Beneficiario | null): void {
  form.pessoaId = value?.pessoa.id ?? null
  form.matricula = value?.matricula ?? ''
  form.tipo = value?.tipo ?? 'TITULAR'
  form.status = value?.status ?? 'ATIVO'
  form.dataAdesao = value?.dataAdesao ?? ''
  selectedPerson.value = value?.pessoa ?? null
  Object.keys(localErrors).forEach((field) => delete localErrors[field])
}

function errorFor(field: string): string {
  return localErrors[field] ?? props.fieldErrors[field] ?? ''
}

function clearError(field: string): void {
  delete localErrors[field]
  emit('clear-field-error', field)
}

function handlePersonSelection(value: BeneficiarioPessoa | null): void {
  selectedPerson.value = value
  clearError('pessoaId')
}

function normalizeMatricula(): void {
  form.matricula = form.matricula.trim().toLocaleUpperCase('pt-BR')
}

function validate(): boolean {
  Object.keys(localErrors).forEach((field) => delete localErrors[field])

  if (form.pessoaId === null) {
    localErrors.pessoaId = 'Selecione uma Pessoa.'
  }
  if (!form.matricula.trim()) {
    localErrors.matricula = 'Informe a matrícula.'
  } else if (form.matricula.trim().length > 64) {
    localErrors.matricula = 'A matrícula deve possuir no máximo 64 caracteres.'
  }
  if (form.dataAdesao && isFutureLocalDate(form.dataAdesao)) {
    localErrors.dataAdesao = 'A data de adesão não pode estar no futuro.'
  }

  return Object.keys(localErrors).length === 0
}

function handleSubmit(): void {
  normalizeMatricula()
  if (props.submitting || !validate() || form.pessoaId === null) {
    return
  }

  emit('submit', {
    pessoaId: form.pessoaId,
    matricula: form.matricula,
    tipo: form.tipo,
    status: form.status,
    dataAdesao: form.dataAdesao || null,
  })
}

watch(() => props.initialValue, applyInitialValue, { immediate: true })
</script>

<template>
  <form class="beneficiary-form" novalidate @submit.prevent="handleSubmit">
    <div
      class="beneficiary-form__field beneficiary-form__field--full"
      role="group"
      aria-labelledby="beneficiario-pessoa-label"
      :aria-invalid="Boolean(errorFor('pessoaId'))"
      :aria-describedby="errorFor('pessoaId') ? 'beneficiario-pessoa-error' : undefined"
    >
      <span id="beneficiario-pessoa-label" class="beneficiary-form__label">Pessoa *</span>
      <PessoaLookup
        v-model="form.pessoaId"
        :selected-person="selectedPerson"
        :disabled="submitting"
        @select="handlePersonSelection"
      />
      <FieldError id="beneficiario-pessoa-error" :message="errorFor('pessoaId')" />
    </div>

    <div class="beneficiary-form__field beneficiary-form__field--full">
      <label for="beneficiario-matricula">Matrícula *</label>
      <input
        id="beneficiario-matricula"
        v-model="form.matricula"
        type="text"
        autocomplete="off"
        :disabled="submitting"
        :aria-invalid="Boolean(errorFor('matricula'))"
        :aria-describedby="errorFor('matricula') ? 'beneficiario-matricula-error' : undefined"
        @input="clearError('matricula')"
        @blur="normalizeMatricula"
      />
      <FieldError id="beneficiario-matricula-error" :message="errorFor('matricula')" />
    </div>

    <div class="beneficiary-form__field">
      <label for="beneficiario-tipo">Tipo *</label>
      <select
        id="beneficiario-tipo"
        v-model="form.tipo"
        :disabled="submitting"
        :aria-invalid="Boolean(errorFor('tipo'))"
        :aria-describedby="errorFor('tipo') ? 'beneficiario-tipo-error' : undefined"
        @change="clearError('tipo')"
      >
        <option value="TITULAR">Titular</option>
        <option value="DEPENDENTE">Dependente</option>
      </select>
      <FieldError id="beneficiario-tipo-error" :message="errorFor('tipo')" />
    </div>

    <div class="beneficiary-form__field">
      <label for="beneficiario-status">Status *</label>
      <select
        id="beneficiario-status"
        v-model="form.status"
        :disabled="submitting"
        :aria-invalid="Boolean(errorFor('status'))"
        :aria-describedby="errorFor('status') ? 'beneficiario-status-error' : undefined"
        @change="clearError('status')"
      >
        <option value="ATIVO">Ativo</option>
        <option value="INATIVO">Inativo</option>
      </select>
      <FieldError id="beneficiario-status-error" :message="errorFor('status')" />
    </div>

    <div class="beneficiary-form__field beneficiary-form__field--full">
      <label for="beneficiario-data-adesao">Data de adesão</label>
      <input
        id="beneficiario-data-adesao"
        v-model="form.dataAdesao"
        type="date"
        :max="maxDate"
        :disabled="submitting"
        :aria-invalid="Boolean(errorFor('dataAdesao'))"
        :aria-describedby="errorFor('dataAdesao') ? 'beneficiario-data-adesao-error' : undefined"
        @input="clearError('dataAdesao')"
      />
      <FieldError id="beneficiario-data-adesao-error" :message="errorFor('dataAdesao')" />
    </div>

    <div class="beneficiary-form__actions beneficiary-form__field--full">
      <button
        type="button"
        class="beneficiary-form__cancel"
        :disabled="submitting"
        @click="emit('cancel')"
      >
        Cancelar
      </button>
      <button type="submit" class="beneficiary-form__submit" :disabled="submitting">
        {{ submitting ? 'Salvando…' : submitLabel }}
      </button>
    </div>
  </form>
</template>

<style scoped>
.beneficiary-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1.1rem;
}

.beneficiary-form__field {
  display: grid;
  align-content: start;
  gap: 0.4rem;
  min-width: 0;
}

.beneficiary-form__field--full {
  grid-column: 1 / -1;
}

.beneficiary-form label,
.beneficiary-form__label {
  font-weight: 700;
}

.beneficiary-form input,
.beneficiary-form select {
  box-sizing: border-box;
  width: 100%;
  min-height: 2.75rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--color-border, #cbd5e1);
  border-radius: 0.6rem;
  background: var(--color-surface, #fff);
  color: inherit;
}

.beneficiary-form input[aria-invalid='true'],
.beneficiary-form select[aria-invalid='true'] {
  border-color: #dc2626;
}

.beneficiary-form__actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.75rem;
  padding-top: 0.5rem;
}

.beneficiary-form__actions button {
  min-height: 2.75rem;
  padding: 0.65rem 1rem;
  border-radius: 0.6rem;
  font-weight: 700;
  cursor: pointer;
}

.beneficiary-form__cancel {
  border: 1px solid var(--color-border, #cbd5e1);
  background: #fff;
  color: inherit;
}

.beneficiary-form__submit {
  border: 1px solid var(--color-primary, #0f766e);
  background: var(--color-primary, #0f766e);
  color: #fff;
}

button:disabled,
input:disabled,
select:disabled {
  cursor: not-allowed;
  opacity: 0.65;
}

@media (max-width: 42rem) {
  .beneficiary-form {
    grid-template-columns: 1fr;
  }

  .beneficiary-form__field--full {
    grid-column: auto;
  }

  .beneficiary-form__actions {
    flex-direction: column-reverse;
  }
}
</style>
