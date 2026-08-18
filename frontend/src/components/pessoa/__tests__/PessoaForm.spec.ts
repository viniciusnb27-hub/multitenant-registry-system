import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import PessoaForm from '../PessoaForm.vue'

describe('PessoaForm', () => {
  it('formata CPF sem bloquear entrada parcial e normaliza o request', async () => {
    const wrapper = mount(PessoaForm)

    await wrapper.get<HTMLInputElement>('#pessoa-nome').setValue('  Ana Lima  ')
    await wrapper.get<HTMLInputElement>('#pessoa-cpf').setValue('52998224725')
    await wrapper.get<HTMLInputElement>('#pessoa-data-nascimento').setValue('1990-01-01')
    await wrapper.get<HTMLInputElement>('#pessoa-email').setValue(' ana@example.com ')

    expect(wrapper.get<HTMLInputElement>('#pessoa-cpf').element.value).toBe('529.982.247-25')

    await wrapper.get('form').trigger('submit')

    expect(wrapper.emitted('submit')?.[0]?.[0]).toEqual({
      nome: 'Ana Lima',
      cpf: '52998224725',
      dataNascimento: '1990-01-01',
      email: 'ana@example.com',
    })
    expect(wrapper.emitted('submit')?.[0]?.[0]).not.toHaveProperty('version')
  })

  it('mantém entrada parcial e apresenta validações locais acessíveis', async () => {
    const wrapper = mount(PessoaForm)

    await wrapper.get<HTMLInputElement>('#pessoa-cpf').setValue('5299')
    expect(wrapper.get<HTMLInputElement>('#pessoa-cpf').element.value).toBe('529.9')

    await wrapper.get('form').trigger('submit')

    expect(wrapper.text()).toContain('Nome é obrigatório.')
    expect(wrapper.text()).toContain('Informe um CPF com 11 dígitos.')
    expect(wrapper.get('#pessoa-cpf').attributes('aria-invalid')).toBe('true')
    expect(wrapper.emitted('submit')).toBeUndefined()
  })

  it('associa fieldErrors do backend ao campo e limpa ao editar', async () => {
    const wrapper = mount(PessoaForm, {
      props: {
        fieldErrors: { cpf: 'CPF inválido' },
      },
    })

    expect(wrapper.text()).toContain('CPF inválido')
    expect(wrapper.get('#pessoa-cpf').attributes('aria-describedby')).toBe('pessoa-cpf-error')

    await wrapper.get<HTMLInputElement>('#pessoa-cpf').setValue('529')

    expect(wrapper.emitted('clear-field-error')?.at(-1)).toEqual(['cpf'])
  })

  it('preenche dados de edição sem expor version como campo', () => {
    const wrapper = mount(PessoaForm, {
      props: {
        pessoa: {
          id: 5,
          nome: 'Ana Lima',
          cpf: '52998224725',
          dataNascimento: null,
          email: null,
          version: 8,
          createdAt: '2026-08-18T12:00:00Z',
          updatedAt: '2026-08-18T12:00:00Z',
        },
      },
    })

    expect(wrapper.get<HTMLInputElement>('#pessoa-nome').element.value).toBe('Ana Lima')
    expect(wrapper.get<HTMLInputElement>('#pessoa-cpf').element.value).toBe('529.982.247-25')
    expect(wrapper.find('[name="version"]').exists()).toBe(false)
  })
})
