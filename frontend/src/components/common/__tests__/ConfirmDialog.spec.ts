import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { afterEach, describe, expect, it } from 'vitest'

import ConfirmDialog from '../ConfirmDialog.vue'

describe('ConfirmDialog', () => {
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('move o foco para a ação segura e permite cancelar com Escape', async () => {
    const trigger = document.createElement('button')
    document.body.append(trigger)
    trigger.focus()

    const wrapper = mount(ConfirmDialog, {
      attachTo: document.body,
      props: {
        open: false,
        title: 'Excluir pessoa?',
        message: 'Essa ação não pode ser desfeita.',
      },
    })

    await wrapper.setProps({ open: true })
    await nextTick()
    expect(document.activeElement?.textContent).toContain('Cancelar')
    expect(wrapper.get('[role="alertdialog"]').attributes('aria-modal')).toBe('true')

    await wrapper.get('[role="alertdialog"]').trigger('keydown', { key: 'Escape' })
    expect(wrapper.emitted('cancel')).toHaveLength(1)
  })

  it('bloqueia ações enquanto a confirmação está em andamento', async () => {
    const wrapper = mount(ConfirmDialog, {
      props: {
        open: true,
        title: 'Excluir?',
        message: 'Confirme a exclusão.',
        loading: true,
      },
    })

    const buttons = wrapper.findAll<HTMLButtonElement>('button')
    expect(buttons.every((button) => button.element.disabled)).toBe(true)
    await wrapper.get('[role="alertdialog"]').trigger('keydown', { key: 'Escape' })
    expect(wrapper.emitted('cancel')).toBeUndefined()
    expect(wrapper.text()).toContain('Processando…')
  })

  it('emite confirmação sem executar a ação internamente', async () => {
    const wrapper = mount(ConfirmDialog, {
      props: {
        open: true,
        title: 'Excluir?',
        message: 'Confirme a exclusão.',
      },
    })

    await wrapper.findAll('button')[1]?.trigger('click')
    expect(wrapper.emitted('confirm')).toHaveLength(1)
  })
})
