export const SESSION_STORAGE_KEYS = {
  accessToken: 'multitenant.accessToken',
  activeTenantId: 'multitenant.activeTenantId',
} as const

function getSessionStorage(): Storage | null {
  if (typeof window === 'undefined') {
    return null
  }

  try {
    return window.sessionStorage
  } catch {
    return null
  }
}

export function readSessionValue(key: string): string | null {
  try {
    return getSessionStorage()?.getItem(key) ?? null
  } catch {
    return null
  }
}

export function writeSessionValue(key: string, value: string): void {
  try {
    getSessionStorage()?.setItem(key, value)
  } catch {
    // A sessão em memória continua válida quando o navegador bloqueia storage.
  }
}

export function removeSessionValue(key: string): void {
  try {
    getSessionStorage()?.removeItem(key)
  } catch {
    // Não há estado persistente a limpar quando o navegador bloqueia storage.
  }
}
