import { createRouter, createWebHistory, type RouteRecordRaw, type RouterHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { useTenantStore } from '@/stores/tenant'

declare module 'vue-router' {
  interface RouteMeta {
    guestOnly?: boolean
    requiresAuth?: boolean
    requiresGlobalAdmin?: boolean
    requiresTenantOperator?: boolean
    requiresActiveTenant?: boolean
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { guestOnly: true },
  },
  {
    path: '/',
    component: () => import('@/layouts/AuthenticatedLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/HomeView.vue'),
      },
      {
        path: 'pessoas',
        name: 'pessoas',
        component: () => import('@/views/PessoasView.vue'),
      },
      {
        path: 'pessoas/nova',
        name: 'pessoa-nova',
        component: () => import('@/views/PessoaFormView.vue'),
        meta: { requiresGlobalAdmin: true },
      },
      {
        path: 'pessoas/:id/editar',
        name: 'pessoa-editar',
        component: () => import('@/views/PessoaFormView.vue'),
        meta: { requiresGlobalAdmin: true },
      },
      {
        path: 'beneficiarios',
        name: 'beneficiarios',
        component: () => import('@/views/BeneficiariosView.vue'),
        meta: {
          requiresTenantOperator: true,
          requiresActiveTenant: true,
        },
      },
      {
        path: 'beneficiarios/novo',
        name: 'beneficiario-novo',
        component: () => import('@/views/BeneficiarioFormView.vue'),
        meta: {
          requiresTenantOperator: true,
          requiresActiveTenant: true,
        },
      },
      {
        path: 'beneficiarios/:id/editar',
        name: 'beneficiario-editar',
        component: () => import('@/views/BeneficiarioFormView.vue'),
        meta: {
          requiresTenantOperator: true,
          requiresActiveTenant: true,
        },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { requiresAuth: true },
  },
]

export function createAppRouter(
  history: RouterHistory = createWebHistory(import.meta.env.BASE_URL),
) {
  const router = createRouter({ history, routes })
  let restoreAttempted = false
  let restorePromise: Promise<unknown> | undefined

  router.beforeEach(async (to) => {
    const authStore = useAuthStore()
    const tenantStore = useTenantStore()

    if (!authStore.isInitialized && !restoreAttempted) {
      restoreAttempted = true
      restorePromise = authStore.restoreSession().catch(() => undefined)
    }

    if (restorePromise) {
      await restorePromise
    }

    if (to.meta.guestOnly && authStore.isAuthenticated) {
      return { name: 'home' }
    }

    if (to.meta.requiresAuth && !authStore.isAuthenticated) {
      return { name: 'login' }
    }

    if (to.meta.requiresGlobalAdmin && !authStore.isGlobalAdmin) {
      return { name: 'pessoas' }
    }

    if (to.meta.requiresTenantOperator && !authStore.isTenantOperator) {
      return { name: 'home' }
    }

    if (to.meta.requiresActiveTenant && !tenantStore.hasActiveTenant) {
      return { name: 'home' }
    }

    return true
  })

  return router
}

export default createAppRouter()
