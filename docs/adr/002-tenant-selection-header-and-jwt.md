# ADR 002 — Seleção de tenant por header e autorização por JWT

## Status

Aceito em 18 de agosto de 2026.

## Contexto

Usuários podem ter acesso a zero, um ou vários tenants. A API precisa permitir a troca do tenant ativo sem novo login, mas um valor fornecido pelo cliente não pode conceder permissão. Também precisamos distinguir cadastro global de Pessoas das operações de Beneficiário, que são tenant-scoped.

## Decisão

O JWT autoriza; o header `X-Tenant-ID` apenas seleciona um tenant entre os autorizados.

O fluxo é:

1. O login valida usuário e senha e emite um JWT HS256.
2. O token contém `userId`, `username`, `roles`, `tenantIds`, `iat`, `exp` e `sub`.
3. O cliente escolhe um dos tenants disponibilizados pela API.
4. Apenas chamadas para `/api/v1/beneficiarios` e seus subcaminhos enviam `X-Tenant-ID`.
5. Depois da autenticação, `TenantContextFilter` valida que há exatamente um header, que o ID segue o formato esperado, que consta em `tenantIds` e que o tenant existe e está ativo.
6. O filtro preenche o `TenantContext`; o service obtém o tenant exclusivamente desse contexto.
7. O contexto é limpo em `finally` ao fim da requisição.

Header ausente ou malformado retorna 400 (`TENANT_REQUIRED` ou `INVALID_TENANT`). Tenant fora das claims, inexistente ou inativo retorna 403 (`TENANT_ACCESS_DENIED`) sem confirmar sua existência. Um recurso de outro tenant retorna 404 (`BENEFICIARY_NOT_FOUND`).

Pessoas não usam `X-Tenant-ID`. Qualquer usuário autenticado pode consultá-las; escrita exige `GLOBAL_ADMIN`. Operações de Beneficiário exigem `TENANT_OPERATOR`, tenant autorizado e tenant ativo.

## Snapshot de autorização

Roles e `tenantIds` representam um snapshot do momento do login. A expiração configurada é de, no máximo, 3600 segundos.

`/auth/me` confirma o usuário no banco, mas preserva roles e IDs autorizados do JWT; `/tenants` cruza os IDs do JWT com tenants atualmente ativos. O filtro repete a checagem de atividade para cada operação tenant-scoped. Por isso, desativar um tenant bloqueia o uso imediatamente. Remover uma role ou um vínculo `app_user_tenant`, sem desativar o tenant, passa a valer no próximo login ou quando o token atual expirar.

Essa latência de revogação é uma decisão conhecida, não uma revogação imediata.

## Alternativas consideradas

### Confiar somente no header

Rejeitada porque qualquer cliente poderia escolher um tenant arbitrário. O header nunca é fonte de permissão.

### Tenant exclusivo no JWT

Um token por tenant simplificaria o contexto, mas exigiria reautenticação ou troca de token a cada mudança e pioraria a experiência de usuários multi-tenant.

### Tenant no subdomínio ou na URL

Pode ser útil para roteamento e identidade visual, mas ainda exigiria autorização e aumentaria a configuração de DNS, proxy e ambiente local. Não eliminaria a necessidade de consultas tenant-safe.

### Revalidar roles e vínculos no banco em toda requisição

Reduziria a janela de revogação, com custo de I/O, maior dependência do banco e menor benefício do token autocontido. Em produção, essa opção poderia ser usada seletivamente, ou substituída por tokens mais curtos, token version, denylist ou introspecção.

## Consequências positivas

- Troca de tenant sem emitir outro token.
- Separação explícita entre seleção e autorização.
- Contexto uniforme para todos os services de Beneficiário.
- Tenant ativo revalidado no banco.
- Contratos globais permanecem livres de informação de tenant.
- O frontend consegue oferecer seleção conveniente sem se tornar autoridade de segurança.

## Consequências negativas

- Todo cliente da API precisa enviar o header nos endpoints tenant-scoped.
- Roles e vínculos removidos podem permanecer válidos até a expiração do token.
- O filtro consulta o banco para confirmar que o tenant está ativo.
- Erros de implementação fora do fluxo padronizado continuariam sendo um risco; por isso, repository e testes também aplicam a barreira.
