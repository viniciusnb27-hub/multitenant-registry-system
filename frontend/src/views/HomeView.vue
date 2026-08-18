<script setup lang="ts">
import { storeToRefs } from 'pinia'

import { useAuthStore } from '@/stores/auth'
import { useTenantStore } from '@/stores/tenant'

const authStore = useAuthStore()
const tenantStore = useTenantStore()
const { isGlobalAdmin, isTenantOperator, user } = storeToRefs(authStore)
const { activeTenant, hasActiveTenant, tenants } = storeToRefs(tenantStore)

function roleLabel(role: string): string {
  const labels: Record<string, string> = {
    GLOBAL_ADMIN: 'Administrador global',
    TENANT_OPERATOR: 'Operador de tenant',
  }

  return labels[role] ?? role
}
</script>

<template>
  <section class="page-stack" aria-labelledby="home-title">
    <header class="page-heading page-heading--welcome">
      <div>
        <p class="eyebrow">Visão geral</p>
        <h1 id="home-title">Olá, {{ user?.nome }}</h1>
        <p>Acesse os módulos disponíveis para o seu perfil.</p>
      </div>
      <span v-if="activeTenant" class="tenant-pill">
        <span aria-hidden="true">●</span>
        {{ activeTenant.nome }}
      </span>
    </header>

    <div class="summary-grid">
      <article class="summary-card">
        <span class="summary-card__label">Perfil</span>
        <strong>{{ user?.username }}</strong>
        <div class="tag-list" aria-label="Perfis de acesso">
          <span v-for="role in user?.roles ?? []" :key="role" class="tag">{{
            roleLabel(role)
          }}</span>
        </div>
      </article>

      <article class="summary-card">
        <span class="summary-card__label">Tenant ativo</span>
        <strong>{{ activeTenant?.nome ?? 'Nenhum tenant disponível' }}</strong>
        <small v-if="activeTenant">{{ activeTenant.id }}</small>
        <small v-else>Os módulos globais continuam disponíveis.</small>
      </article>

      <article class="summary-card">
        <span class="summary-card__label">Tenants autorizados</span>
        <strong>{{ tenants.length }}</strong>
        <small>
          {{ tenants.length === 1 ? 'tenant disponível' : 'tenants disponíveis' }}
        </small>
      </article>
    </div>

    <section aria-labelledby="modules-title">
      <div class="section-heading">
        <div>
          <p class="eyebrow">Atalhos</p>
          <h2 id="modules-title">Módulos</h2>
        </div>
      </div>

      <div class="module-grid">
        <RouterLink class="module-card" to="/pessoas">
          <span class="module-card__icon" aria-hidden="true">◎</span>
          <span>
            <strong>Pessoas</strong>
            <small>Consulte o cadastro global de pessoas.</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </RouterLink>

        <RouterLink
          v-if="isTenantOperator && hasActiveTenant"
          class="module-card"
          to="/beneficiarios"
        >
          <span class="module-card__icon" aria-hidden="true">◇</span>
          <span>
            <strong>Beneficiários</strong>
            <small>Gerencie registros do tenant selecionado.</small>
          </span>
          <span class="module-card__arrow" aria-hidden="true">→</span>
        </RouterLink>

        <article
          v-else-if="isTenantOperator && !hasActiveTenant"
          class="module-card module-card--disabled"
        >
          <span class="module-card__icon" aria-hidden="true">◇</span>
          <span>
            <strong>Beneficiários</strong>
            <small>Nenhum tenant está disponível para este módulo.</small>
          </span>
        </article>
      </div>

      <p v-if="isGlobalAdmin" class="permission-note">
        Seu perfil de administrador permite operações de escrita no cadastro global de Pessoas.
      </p>
    </section>
  </section>
</template>
