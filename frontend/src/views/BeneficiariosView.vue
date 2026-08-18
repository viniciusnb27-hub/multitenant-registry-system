<script setup lang="ts">
import { storeToRefs } from 'pinia'

import { useTenantStore } from '@/stores/tenant'

const tenantStore = useTenantStore()
const { activeTenant } = storeToRefs(tenantStore)
</script>

<template>
  <section class="page-stack" aria-labelledby="beneficiarios-title">
    <header class="page-heading">
      <div>
        <p class="eyebrow">Módulo por tenant</p>
        <h1 id="beneficiarios-title">Beneficiários do tenant {{ activeTenant?.nome }}</h1>
        <p>Os dados deste módulo sempre respeitam o tenant selecionado.</p>
      </div>
      <span class="scope-badge scope-badge--tenant">{{ activeTenant?.nome }}</span>
    </header>

    <article class="placeholder-panel">
      <span class="placeholder-panel__icon" aria-hidden="true">◇</span>
      <h2>Módulo preparado</h2>
      <p>
        Listagem, filtros e manutenção de Beneficiários serão disponibilizados na próxima etapa.
      </p>
    </article>
  </section>
</template>
