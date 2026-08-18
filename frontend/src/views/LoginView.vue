<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppAlert from '@/components/AppAlert.vue'
import LoadingIndicator from '@/components/LoadingIndicator.vue'
import { useAuthStore } from '@/stores/auth'
import { getApiErrorMessage, getApiProblem } from '@/utils/problem'

const authStore = useAuthStore()
const router = useRouter()

const username = ref('')
const password = ref('')
const isSubmitting = ref(false)
const errorMessage = ref('')
const correlationId = ref('')
const fieldErrors = reactive({
  username: '',
  password: '',
})

const isBusy = computed(() => isSubmitting.value || authStore.isLoading)

function validate(): boolean {
  fieldErrors.username = username.value.trim() ? '' : 'Informe o usuário.'
  fieldErrors.password = password.value ? '' : 'Informe a senha.'

  return !fieldErrors.username && !fieldErrors.password
}

async function submit(): Promise<void> {
  errorMessage.value = ''
  correlationId.value = ''

  if (!validate()) {
    return
  }

  isSubmitting.value = true

  try {
    await authStore.login({
      username: username.value.trim(),
      password: password.value,
    })
    password.value = ''
    await router.replace('/')
  } catch (error: unknown) {
    const problem = getApiProblem(error)
    errorMessage.value =
      problem?.code === 'INVALID_CREDENTIALS'
        ? 'Usuário ou senha inválidos.'
        : getApiErrorMessage(error, 'Não foi possível entrar. Tente novamente em instantes.')
    correlationId.value = problem?.correlationId ?? ''
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-hero" aria-labelledby="system-title">
      <div class="login-hero__content">
        <span class="login-hero__mark" aria-hidden="true">M</span>
        <p class="eyebrow eyebrow--light">Gestão segura por tenant</p>
        <h1 id="system-title">Multitenant Registry</h1>
        <p>
          Uma experiência única para gerenciar Pessoas globais e Beneficiários isolados por tenant.
        </p>
      </div>
      <div class="login-hero__decoration" aria-hidden="true" />
    </section>

    <section class="login-panel" aria-labelledby="login-title">
      <div class="login-card">
        <header>
          <p class="eyebrow">Área segura</p>
          <h2 id="login-title">Acesse sua conta</h2>
          <p>Use suas credenciais para continuar.</p>
        </header>

        <AppAlert
          v-if="errorMessage"
          variant="error"
          title="Não foi possível entrar"
          :message="errorMessage"
          :correlation-id="correlationId"
        />

        <form class="login-form" novalidate @submit.prevent="submit">
          <div class="form-field">
            <label for="username">Usuário</label>
            <input
              id="username"
              v-model="username"
              name="username"
              type="text"
              autocomplete="username"
              required
              :aria-invalid="Boolean(fieldErrors.username)"
              :aria-describedby="fieldErrors.username ? 'username-error' : undefined"
              :disabled="isBusy"
              @input="fieldErrors.username = ''"
            />
            <span v-if="fieldErrors.username" id="username-error" class="field-error" role="alert">
              {{ fieldErrors.username }}
            </span>
          </div>

          <div class="form-field">
            <label for="password">Senha</label>
            <input
              id="password"
              v-model="password"
              name="password"
              type="password"
              autocomplete="current-password"
              required
              :aria-invalid="Boolean(fieldErrors.password)"
              :aria-describedby="fieldErrors.password ? 'password-error' : undefined"
              :disabled="isBusy"
              @input="fieldErrors.password = ''"
            />
            <span v-if="fieldErrors.password" id="password-error" class="field-error" role="alert">
              {{ fieldErrors.password }}
            </span>
          </div>

          <button class="button button--primary button--full" type="submit" :disabled="isBusy">
            <LoadingIndicator v-if="isBusy" compact label="Entrando…" />
            <span v-else>Entrar</span>
          </button>
        </form>
      </div>
    </section>
  </main>
</template>
