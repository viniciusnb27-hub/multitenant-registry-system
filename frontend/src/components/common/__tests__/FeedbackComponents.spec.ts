import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import EmptyState from '../EmptyState.vue'
import FieldError from '../FieldError.vue'

describe('componentes comuns de feedback', () => {
  it('exibe estado vazio com uma ação opcional', () => {
    const wrapper = mount(EmptyState, {
      props: {
        title: 'Nenhum resultado',
        message: 'Ajuste os filtros.',
      },
      slots: {
        actions: '<button type="button">Limpar filtros</button>',
      },
    })

    expect(wrapper.text()).toContain('Nenhum resultado')
    expect(wrapper.text()).toContain('Ajuste os filtros.')
    expect(wrapper.get('button').text()).toBe('Limpar filtros')
  })

  it('renderiza erro de campo com associação por id somente quando há mensagem', async () => {
    const wrapper = mount(FieldError, {
      props: {
        id: 'cpf-error',
      },
    })

    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    await wrapper.setProps({ message: 'CPF inválido.' })
    expect(wrapper.get('[role="alert"]').attributes('id')).toBe('cpf-error')
    expect(wrapper.text()).toBe('CPF inválido.')
  })
})
