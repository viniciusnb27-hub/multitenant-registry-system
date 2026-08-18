import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, type Router } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { createAppRouter } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { useTenantStore } from '@/stores/tenant'
import type { AuthenticatedUser } from '@/types/auth'
import type { TenantSummary } from '@/types/tenant'

const curitiba: TenantSummary = {
  id: 'unimed-curitiba',
  nome: 'Unimed Curitiba',
}

const florianopolis: TenantSummary = {
  id: 'unimed-florianopolis',
  nome: 'Unimed Florianópolis',
}

const daniela: AuthenticatedUser = {
  id: 4,
  nome: 'Daniela',
  username: 'daniela',
  roles: ['GLOBAL_ADMIN'],
  tenants: [],
}

const fabricio: AuthenticatedUser = {
  id: 3,
  nome: 'Fabrício',
  username: 'fabricio',
  roles: ['TENANT_OPERATOR'],
  tenants: [curitiba],
}

const osvaldo: AuthenticatedUser = {
  id: 2,
  nome: 'Osvaldo',
  username: 'osvaldo',
  roles: ['TENANT_OPERATOR'],
  tenants: [curitiba, florianopolis],
}

const admin: AuthenticatedUser = {
  id: 1,
  nome: 'Administrador',
  username: 'admin',
  roles: ['GLOBAL_ADMIN', 'TENANT_OPERATOR'],
  tenants: [curitiba, florianopolis, { id: 'unimed-joinville', nome: 'Unimed Joinville' }],
}

async function navigate(router: Router, path: string): Promise<void> {
  await router.push(path)
  await router.isReady()
}

describe('router guards', () => {
  beforeEach(() => {
    sessionStorage.clear()
    setActivePinia(createPinia())
  })

  it('redirects a protected route to login without an authenticated session', async () => {
    const authStore = useAuthStore()
    authStore.$patch({ isInitialized: true })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/pessoas')

    expect(router.currentRoute.value.name).toBe('login')
  })

  it('allows Daniela to access Pessoas but blocks Beneficiários', async () => {
    const authStore = useAuthStore()
    authStore.$patch({ accessToken: 'token', user: daniela, isInitialized: true })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/pessoas')
    expect(router.currentRoute.value.name).toBe('pessoas')

    await navigate(router, '/beneficiarios')
    expect(router.currentRoute.value.name).toBe('home')
  })

  it('allows only GLOBAL_ADMIN to open Pessoa write routes', async () => {
    const authStore = useAuthStore()
    authStore.$patch({
      accessToken: 'token',
      user: { ...fabricio, roles: [...fabricio.roles], tenants: [...fabricio.tenants] },
      isInitialized: true,
    })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/pessoas/nova')
    expect(router.currentRoute.value.name).toBe('pessoas')

    authStore.$patch({
      user: { ...daniela, roles: [...daniela.roles], tenants: [...daniela.tenants] },
    })
    await navigate(router, '/pessoas/1/editar')
    expect(router.currentRoute.value.name).toBe('pessoa-editar')
  })

  it('allows Fabrício to access Beneficiários with his active tenant', async () => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()
    authStore.$patch({ accessToken: 'token', user: fabricio, isInitialized: true })
    tenantStore.$patch({ tenants: [curitiba], activeTenantId: curitiba.id })
    const router = createAppRouter(createMemoryHistory())

    expect(authStore.isTenantOperator).toBe(true)
    expect(tenantStore.hasActiveTenant).toBe(true)

    await navigate(router, '/beneficiarios')

    expect(router.currentRoute.value.name).toBe('beneficiarios')
  })

  it('protects every Beneficiário form route with role and active tenant', async () => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()
    authStore.$patch({ accessToken: 'token', user: fabricio, isInitialized: true })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/beneficiarios/novo')
    expect(router.currentRoute.value.name).toBe('home')

    tenantStore.$patch({ tenants: [curitiba], activeTenantId: curitiba.id })
    expect(authStore.isTenantOperator).toBe(true)
    expect(tenantStore.hasActiveTenant).toBe(true)
    await navigate(router, '/beneficiarios/42/editar')
    expect(router.currentRoute.value.name).toBe('beneficiario-editar')
  })

  it('restores Osvaldo and his selected tenant before opening Beneficiários', async () => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()
    authStore.$patch({ accessToken: 'stored-token', user: null, isInitialized: false })
    const restoreSession = vi.spyOn(authStore, 'restoreSession').mockImplementation(async () => {
      authStore.$patch({ user: osvaldo, isInitialized: true })
      tenantStore.$patch({
        tenants: [curitiba, florianopolis],
        activeTenantId: florianopolis.id,
      })
      return true
    })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/beneficiarios')

    expect(restoreSession).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('beneficiarios')
    expect(tenantStore.activeTenantId).toBe(florianopolis.id)
  })

  it('shares a single session restoration between concurrent navigations', async () => {
    const authStore = useAuthStore()
    authStore.$patch({ accessToken: 'stored-token', user: null, isInitialized: false })
    let finishRestore: (() => void) | undefined
    const restoreSession = vi.spyOn(authStore, 'restoreSession').mockImplementation(
      () =>
        new Promise<boolean>((resolve) => {
          finishRestore = () => {
            authStore.$patch({ user: osvaldo, isInitialized: true })
            resolve(true)
          }
        }),
    )
    const router = createAppRouter(createMemoryHistory())

    const firstNavigation = router.push('/pessoas')
    await vi.waitFor(() => expect(restoreSession).toHaveBeenCalledOnce())
    const secondNavigation = router.push('/')
    finishRestore?.()
    await Promise.allSettled([firstNavigation, secondNavigation])

    expect(restoreSession).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('home')
  })

  it('redirects an authenticated user away from login', async () => {
    const authStore = useAuthStore()
    authStore.$patch({ accessToken: 'token', user: daniela, isInitialized: true })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/login')

    expect(router.currentRoute.value.name).toBe('home')
  })

  it('allows admin to access Pessoas and Beneficiários with one of his three tenants', async () => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()
    authStore.$patch({ accessToken: 'token', user: admin, isInitialized: true })
    tenantStore.$patch({ tenants: admin.tenants, activeTenantId: curitiba.id })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/pessoas')
    expect(router.currentRoute.value.name).toBe('pessoas')

    await navigate(router, '/beneficiarios')
    expect(router.currentRoute.value.name).toBe('beneficiarios')
    expect(tenantStore.tenants).toHaveLength(3)
  })

  it('shows NotFound only to authenticated users without creating a redirect loop', async () => {
    const authStore = useAuthStore()
    authStore.$patch({ accessToken: 'token', user: daniela, isInitialized: true })
    const router = createAppRouter(createMemoryHistory())

    await navigate(router, '/rota-inexistente')

    expect(router.currentRoute.value.name).toBe('not-found')
  })
})
