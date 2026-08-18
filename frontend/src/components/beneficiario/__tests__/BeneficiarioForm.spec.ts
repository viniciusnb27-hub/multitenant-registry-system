import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import type { Beneficiario } from '@/types/beneficiario'
import BeneficiarioForm from '../BeneficiarioForm.vue'

const EXISTING_BENEFICIARY: Beneficiario = {
  id: 10,
  pessoa: { id: 7, nome: 'Ana da Silva', cpf: '52998224725' },
  matricula: 'MAT-010',
  tipo: 'TITULAR',
  status: 'ATIVO',
  dataAdesao: '2024-01-10',
  version: 4,
  createdAt: '2024-01-10T10:00:00Z',
  updatedAt: '2024-01-10T10:00:00Z',
}

describe('BeneficiarioForm', () => {
  it('normaliza matrícula e emite somente os campos mutáveis do contrato', async () => {
    const wrapper = mount(BeneficiarioForm, {
      props: { initialValue: EXISTING_BENEFICIARY },
    })

    await wrapper.get<HTMLInputElement>('#beneficiario-matricula').setValue('  abc-123  ')
    await wrapper.get('form').trigger('submit')

    const payload = wrapper.emitted('submit')?.[0]?.[0]
    expect(payload).toEqual({
      pessoaId: 7,
      matricula: 'ABC-123',
      tipo: 'TITULAR',
      status: 'ATIVO',
      dataAdesao: '2024-01-10',
    })
    expect(Object.hasOwn(payload as object, 'version')).toBe(false)
    expect(Object.hasOwn(payload as object, 'tenantId')).toBe(false)
  })

  it('associa fieldErrors do backend aos campos correspondentes', () => {
    const wrapper = mount(BeneficiarioForm, {
      props: {
        initialValue: EXISTING_BENEFICIARY,
        fieldErrors: {
          matricula: 'Matrícula inválida',
          dataAdesao: 'Data de adesão inválida',
        },
      },
    })

    expect(wrapper.get('#beneficiario-matricula').attributes('aria-invalid')).toBe('true')
    expect(wrapper.get('#beneficiario-matricula-error').text()).toBe('Matrícula inválida')
    expect(wrapper.get('#beneficiario-data-adesao-error').text()).toBe('Data de adesão inválida')
  })
})
