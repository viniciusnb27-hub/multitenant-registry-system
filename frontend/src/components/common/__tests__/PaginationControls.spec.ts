import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import PaginationControls from '../PaginationControls.vue'

describe('PaginationControls', () => {
  it('exibe o intervalo e navega usando páginas zero-based', async () => {
    const wrapper = mount(PaginationControls, {
      props: {
        page: 1,
        size: 20,
        totalElements: 45,
        totalPages: 3,
      },
    })

    expect(wrapper.text()).toContain('21–40 de 45')
    expect(wrapper.text()).toContain('Página 2 de 3')

    const buttons = wrapper.findAll('button')
    await buttons[0]?.trigger('click')
    await buttons[1]?.trigger('click')

    expect(wrapper.emitted('pageChange')).toEqual([[0], [2]])
  })

  it('oferece somente os tamanhos permitidos e emite a mudança', async () => {
    const wrapper = mount(PaginationControls, {
      props: {
        page: 0,
        size: 20,
        totalElements: 1,
        totalPages: 1,
      },
    })

    expect(wrapper.findAll('option').map((option) => option.text())).toEqual([
      '10',
      '20',
      '50',
      '100',
    ])

    await wrapper.get('select').setValue('100')
    expect(wrapper.emitted('sizeChange')).toEqual([[100]])
    expect(
      wrapper.get<HTMLButtonElement>('button[aria-label="Página anterior"]').element.disabled,
    ).toBe(true)
    expect(
      wrapper.get<HTMLButtonElement>('button[aria-label="Próxima página"]').element.disabled,
    ).toBe(true)
  })
})
