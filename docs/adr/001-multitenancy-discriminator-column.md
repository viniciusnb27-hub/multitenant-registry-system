# ADR 001 — Multitenancy por coluna discriminadora

## Status

Aceito em 18 de agosto de 2026.

## Contexto

O sistema mantém Pessoas em um cadastro global e Beneficiários vinculados a uma operadora. Um mesmo usuário pode operar mais de um tenant, uma mesma Pessoa pode ser Beneficiária em tenants diferentes e a matrícula precisa ser única somente dentro do tenant.

A entrega também precisa ser simples de executar: uma instância Oracle, migrations automáticas e todo o ambiente iniciado por Docker Compose. Ao mesmo tempo, qualquer leitura ou alteração cross-tenant deve ser impedida sem revelar que o recurso existe.

## Decisão

Adotamos banco compartilhado, schema compartilhado e a coluna discriminadora `tenant_id` em `beneficiario`.

- `pessoa` continua global e não possui `tenant_id`.
- `beneficiario.tenant_id` é obrigatório, referencia `tenant.id` e é imutável no mapeamento JPA.
- A unicidade da matrícula é garantida por `(tenant_id, matricula)`.
- O tenant não é aceito em DTOs de Beneficiário; ele vem do `TenantContext` validado.
- Busca, atualização e exclusão por ID usam sempre `id + tenantId`.
- Listagens incluem `tenantId` na consulta ao banco.
- Um ID pertencente a outro tenant produz o mesmo 404 de um ID inexistente.
- O repositório de Beneficiário não expõe `findById`, `findAll` ou `deleteById` genéricos. A única consulta global é `existsByPessoaId`, usada para impedir a exclusão de uma Pessoa referenciada.

O banco reforça a decisão com chave estrangeira, unique composto e índices iniciados por `tenant_id` nos principais caminhos de consulta.

## Alternativas consideradas

### Schema por tenant

Oferece uma fronteira lógica mais forte, mas exige provisionamento, roteamento de conexão e execução coordenada de migrations para cada schema. Para este desafio, o ganho não compensa a complexidade operacional.

### Banco por tenant

Oferece o maior isolamento e reduz o blast radius, mas multiplica bancos, pools, credenciais, observabilidade, backups e migrations. Seria uma opção para requisitos regulatórios ou de isolamento extremo.

### Row-Level Security

Poderia adicionar uma barreira no próprio Oracle. Não foi adotada para manter a solução portável no nível da aplicação e proporcional ao escopo, mas é uma evolução possível como defesa adicional.

## Consequências positivas

- Uma única instância Oracle e uma única sequência de migrations.
- Menor custo e menor sobrecarga de provisionamento.
- Execução local reproduzível com Docker Compose.
- Matrícula igual em tenants diferentes sem duplicar Pessoas.
- Paginação e relatórios por tenant permanecem simples.
- Isolamento verificável em consultas reais do Oracle e em testes cross-tenant.

## Consequências negativas

- O isolamento é lógico, não físico.
- Uma consulta implementada sem o discriminador poderia vazar dados.
- Uma falha no banco possui blast radius maior.
- Tabelas e índices são compartilhados, com possibilidade de noisy neighbor.
- Crescimento e manutenção afetam o conjunto de tenants.

## Mitigações e evolução

As mitigações atuais são o contexto centralizado, autorização do tenant pelo JWT, repositories tenant-safe, constraints, índices, paginação limitada e testes com Oracle real.

Para dezenas de milhões de Beneficiários, avaliaríamos particionamento por tenant, novos índices com tenant como prefixo conforme os planos de execução, keyset pagination para páginas profundas, ajuste de fetch size JDBC, cache seletivo, arquivamento e observabilidade por tenant. Réplicas de leitura dependeriam das capacidades e da topologia Oracle adotadas. Essas otimizações não fazem parte da implementação atual.
