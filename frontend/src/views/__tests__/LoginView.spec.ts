import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import LoginView from '../LoginView.vue'

const { authStoreMock, getApiErrorMessageMock, getApiProblemMock, loginMock } = vi.hoisted(() => {
  const login = vi.fn()

  return {
    loginMock: login,
    authStoreMock: {
      isLoading: false,
      login,
    },
    getApiProblemMock: vi.fn(),
    getApiErrorMessageMock: vi.fn(),
  }
})

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => authStoreMock,
}))

vi.mock('@/utils/problem', () => ({
  getApiProblem: getApiProblemMock,
  getApiErrorMessage: getApiErrorMessageMock,
}))

interface MountedLogin {
  router: Router
  wrapper: VueWrapper
}

async function mountLogin(): Promise<MountedLogin> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: LoginView },
      { path: '/', component: { template: '<div>Home</div>' } },
    ],
  })
  await router.push('/login')
  await router.isReady()

  return {
    router,
    wrapper: mount(LoginView, {
      global: {
        plugins: [router],
      },
    }),
  }
}

function deferred(): { promise: Promise<void>; resolve: () => void } {
  let resolvePromise: (() => void) | undefined
  const promise = new Promise<void>((resolve) => {
    resolvePromise = resolve
  })

  return {
    promise,
    resolve: () => resolvePromise?.(),
  }
}

describe('LoginView', () => {
  beforeEach(() => {
    loginMock.mockReset()
    getApiProblemMock.mockReset()
    getApiErrorMessageMock.mockReset()
    getApiErrorMessageMock.mockReturnValue('Não foi possível entrar.')
    authStoreMock.isLoading = false
  })

  it('valida os dois campos obrigatórios antes de chamar o backend', async () => {
    const { wrapper } = await mountLogin()

    await wrapper.get('form').trigger('submit')

    expect(wrapper.text()).toContain('Informe o usuário.')
    expect(wrapper.text()).toContain('Informe a senha.')
    expect(loginMock).not.toHaveBeenCalled()
  })

  it('envia as credenciais, mostra loading, limpa a senha e navega após sucesso', async () => {
    const pendingLogin = deferred()
    loginMock.mockReturnValueOnce(pendingLogin.promise)
    const { router, wrapper } = await mountLogin()

    await wrapper.get<HTMLInputElement>('#username').setValue(' osvaldo ')
    await wrapper.get<HTMLInputElement>('#password').setValue('senha-de-teste')
    await wrapper.get('form').trigger('submit')

    const submitButton = wrapper.get<HTMLButtonElement>('button[type="submit"]')
    expect(submitButton.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toContain('Entrando…')
    expect(loginMock).toHaveBeenCalledWith({
      username: 'osvaldo',
      password: 'senha-de-teste',
    })

    pendingLogin.resolve()
    await flushPromises()

    expect(wrapper.get<HTMLInputElement>('#password').element.value).toBe('')
    expect(router.currentRoute.value.fullPath).toBe('/')
  })

  it('exibe uma mensagem segura para credenciais inválidas', async () => {
    const loginError = new Error('unauthorized')
    loginMock.mockRejectedValueOnce(loginError)
    getApiProblemMock.mockReturnValueOnce({
      code: 'INVALID_CREDENTIALS',
      correlationId: 'correlation-test',
    })
    const { wrapper } = await mountLogin()

    await wrapper.get<HTMLInputElement>('#username').setValue('usuario')
    await wrapper.get<HTMLInputElement>('#password').setValue('senha-incorreta')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('Usuário ou senha inválidos.')
    expect(wrapper.text()).toContain('Código de atendimento: correlation-test')
    expect(wrapper.text()).not.toContain('unauthorized')
  })
})
