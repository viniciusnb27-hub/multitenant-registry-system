<script setup lang="ts">
import { computed, reactive, watch } from 'vue'

import FieldError from '../common/FieldError.vue'
import type { Pessoa, PessoaCreateRequest } from '../../types/pessoa'
import { formatCpf, isCpfComplete, normalizeCpf } from '../../utils/cpf'
import { isFutureLocalDate, normalizeOptionalLocalDate, todayLocalDate } from '../../utils/date'

type PessoaField = 'nome' | 'cpf' | 'dataNascimento' | 'email'

const props = withDefaults(
  defineProps<{
    pessoa?: Pessoa | null
    submitting?: boolean
    fieldErrors?: Record<string, string>
    submitLabel?: string
  }>(),
  {
    pessoa: null,
    submitting: false,
    fieldErrors: () => ({}),
    submitLabel: 'Salvar Pessoa',
  },
)

const emit = defineEmits<{
  submit: [request: PessoaCreateRequest]
  cancel: []
  'clear-field-error': [field: PessoaField]
}>()

const form = reactive({
  nome: '',
  cpf: '',
  dataNascimento: '',
  email: '',
})

const clientErrors = reactive<Partial<Record<PessoaField, string>>>({})
const today = todayLocalDate()

watch(
  () => props.pessoa,
  (pessoa) => {
    form.nome = pessoa?.nome ?? ''
    form.cpf = formatCpf(pessoa?.cpf ?? '')
    form.dataNascimento = pessoa?.dataNascimento ?? ''
    form.email = pessoa?.email ?? ''
    clearClientErrors()
  },
  { immediate: true },
)

const isDisabled = computed(() => props.submitting)

function fieldError(field: PessoaField): string {
  return clientErrors[field] ?? props.fieldErrors[field] ?? ''
}

function errorId(field: PessoaField): string {
  return `pessoa-${field}-error`
}

function clearClientErrors(): void {
  for (const field of Object.keys(clientErrors) as PessoaField[]) {
    delete clientErrors[field]
  }
}

function clearError(field: PessoaField): void {
  delete clientErrors[field]
  emit('clear-field-error', field)
}

function handleCpfInput(event: Event): void {
  const input = event.target as HTMLInputElement
  form.cpf = formatCpf(input.value)
  input.value = form.cpf
  clearError('cpf')
}

function validate(): boolean {
  clearClientErrors()

  const nome = form.nome.trim()
  if (!nome) {
    clientErrors.nome = 'Nome é obrigatório.'
  } else if (nome.length < 2 || nome.length > 150) {
    clientErrors.nome = 'Nome deve possuir entre 2 e 150 caracteres.'
  }

  const cpf = normalizeCpf(form.cpf)
  if (!cpf) {
    clientErrors.cpf = 'CPF é obrigatório.'
  } else if (!isCpfComplete(cpf)) {
    clientErrors.cpf = 'Informe um CPF com 11 dígitos.'
  }

  if (form.dataNascimento && isFutureLocalDate(form.dataNascimento)) {
    clientErrors.dataNascimento = 'Data de nascimento não pode estar no futuro.'
  }

  const email = form.email.trim()
  if (email.length > 254) {
    clientErrors.email = 'Email deve possuir no máximo 254 caracteres.'
  } else if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/u.test(email)) {
    clientErrors.email = 'Informe um email válido.'
  }

  return Object.keys(clientErrors).length === 0
}

function handleSubmit(): void {
  if (props.submitting || !validate()) {
    return
  }

  emit('submit', {
    nome: form.nome.trim(),
    cpf: normalizeCpf(form.cpf),
    dataNascimento: normalizeOptionalLocalDate(form.dataNascimento),
    email: form.email.trim() || null,
  })
}
</script>

<template>
  <form class="resource-form" novalidate @submit.prevent="handleSubmit">
    <div class="resource-form__grid">
      <div class="form-field resource-form__wide">
        <label for="pessoa-nome">Nome</label>
        <input
          id="pessoa-nome"
          v-model="form.nome"
          name="nome"
          type="text"
          autocomplete="name"
          required
          :disabled="isDisabled"
          :aria-invalid="Boolean(fieldError('nome'))"
          :aria-describedby="fieldError('nome') ? errorId('nome') : undefined"
          @input="clearError('nome')"
        />
        <FieldError :id="errorId('nome')" :message="fieldError('nome')" />
      </div>

      <div class="form-field">
        <label for="pessoa-cpf">CPF</label>
        <input
          id="pessoa-cpf"
          name="cpf"
          type="text"
          inputmode="numeric"
          autocomplete="off"
          maxlength="14"
          placeholder="000.000.000-00"
          required
          :value="form.cpf"
          :disabled="isDisabled"
          :aria-invalid="Boolean(fieldError('cpf'))"
          :aria-describedby="fieldError('cpf') ? errorId('cpf') : undefined"
          @input="handleCpfInput"
        />
        <FieldError :id="errorId('cpf')" :message="fieldError('cpf')" />
      </div>

      <div class="form-field">
        <label for="pessoa-data-nascimento">Data de nascimento</label>
        <input
          id="pessoa-data-nascimento"
          v-model="form.dataNascimento"
          name="dataNascimento"
          type="date"
          :max="today"
          :disabled="isDisabled"
          :aria-invalid="Boolean(fieldError('dataNascimento'))"
          :aria-describedby="fieldError('dataNascimento') ? errorId('dataNascimento') : undefined"
          @input="clearError('dataNascimento')"
        />
        <FieldError :id="errorId('dataNascimento')" :message="fieldError('dataNascimento')" />
      </div>

      <div class="form-field resource-form__wide">
        <label for="pessoa-email">Email</label>
        <input
          id="pessoa-email"
          v-model="form.email"
          name="email"
          type="email"
          autocomplete="email"
          :disabled="isDisabled"
          :aria-invalid="Boolean(fieldError('email'))"
          :aria-describedby="fieldError('email') ? errorId('email') : undefined"
          @input="clearError('email')"
        />
        <FieldError :id="errorId('email')" :message="fieldError('email')" />
      </div>
    </div>

    <div class="resource-form__actions">
      <button
        class="button button--secondary"
        type="button"
        :disabled="isDisabled"
        @click="emit('cancel')"
      >
        Cancelar
      </button>
      <button class="button button--primary" type="submit" :disabled="isDisabled">
        {{ submitting ? 'Salvando…' : submitLabel }}
      </button>
    </div>
  </form>
</template>
