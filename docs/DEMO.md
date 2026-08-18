# Roteiro de demonstração

Este roteiro cobre os pontos centrais em aproximadamente 5 a 8 minutos. Ele pressupõe o seed original; quando precisar restaurá-lo, veja o aviso de reset no README antes de remover volumes.

## Preparação

Suba a aplicação e deixe a tela de login aberta:

```bash
docker compose up --build
```

- Frontend: <http://localhost:8081>
- Swagger: <http://localhost:8080/swagger-ui/index.html>
- Health: <http://localhost:8080/actuator/health>

As credenciais abaixo são exclusivamente demonstrativas.

## 1. Arquitetura — 30 a 60 segundos

Explique o recorte antes de navegar:

- Pessoa é um cadastro global, sem `tenantId`.
- Beneficiário pertence a um tenant e carrega a referência para a Pessoa global.
- O frontend Vue é servido pelo Nginx, que encaminha `/api` ao backend Spring Boot.
- O backend usa JWT para autorização e `X-Tenant-ID` para selecionar o tenant ativo.
- Oracle armazena todos os tenants em schema compartilhado; Flyway cria schema e seed automaticamente.

Enfatize que o frontend melhora a experiência, mas a barreira de segurança está no backend e nas consultas ao banco.

## 2. Login com Daniela — cadastro global

Entre com:

```text
usuário: daniela
senha: Daniela@123
```

Mostre:

- role `GLOBAL_ADMIN` na página inicial;
- zero tenants disponíveis;
- menu e CRUD de Pessoas;
- ausência do seletor e do menu de Beneficiários.

Abra Pessoas e filtre por `Joao`. Daniela pode consultar e editar o cadastro global, mas não pode operar Beneficiários porque não possui `TENANT_OPERATOR` nem tenant.

## 3. Login com Fabrício — um tenant

Saia e entre com:

```text
usuário: fabricio
senha: Fabricio@123
```

Mostre:

- role `TENANT_OPERATOR`;
- único tenant `Unimed Curitiba`, selecionado automaticamente;
- menu de Beneficiários disponível;
- consulta global de Pessoas sem botões administrativos.

Na listagem de Beneficiários, filtre a matrícula por `ABC-123`. O resultado do seed é Joao da Silva no tenant Curitiba.

## 4. Login com Osvaldo — troca de tenant

Saia e entre com:

```text
usuário: osvaldo
senha: Osvaldo@123
```

Mostre os dois tenants permitidos no seletor:

- `Unimed Curitiba`;
- `Unimed Florianópolis`.

Abra Beneficiários em Curitiba e observe a lista. Troque para Florianópolis e destaque que os dados antigos desaparecem antes da nova carga. As listas e totais são diferentes porque todas as consultas incluem o tenant selecionado.

## 5. Pessoa compartilhada e matrícula por tenant

Ainda com Osvaldo:

1. Selecione Curitiba e filtre por matrícula `ABC-123`.
2. Mostre Joao da Silva, Pessoa global de ID 1.
3. Troque para Florianópolis e repita o filtro.
4. Mostre novamente Joao da Silva com a mesma matrícula.

Esse seed demonstra duas regras sem criar dados durante a apresentação:

- a mesma Pessoa pode ser Beneficiária em mais de um tenant;
- a mesma matrícula pode existir em tenants diferentes, pois a unique é `(tenant_id, matricula)`.

Se quiser demonstrar a barreira diretamente, execute no `docs/requests.http` a consulta do Beneficiário 22 usando Curitiba. O ID 22 pertence a Florianópolis, mas a resposta com Curitiba é 404 `BENEFICIARY_NOT_FOUND`, igual a um ID inexistente.

## 6. Uma ou duas validações

Escolha somente as que couberem no tempo.

### CPF inválido

Entre como `admin` (`Admin@123`), abra **Nova Pessoa** e informe um CPF inválido, como `111.111.111-11`. Mostre a mensagem junto ao campo. A API também valida e normaliza CPF; a interface não é a única proteção.

### Pessoa em uso

Ainda como admin, tente excluir Joao da Silva. Confirme a operação. Como a Pessoa possui Beneficiários, o backend responde 409 `PERSON_IN_USE` e nenhum dado é removido.

### Matrícula duplicada

Como admin ou Osvaldo, selecione Curitiba e tente criar um Beneficiário com a matrícula `ABC-123`. A API responde 409 `MATRICULA_ALREADY_EXISTS`. A validação amigável é complementada pela constraint Oracle, que protege também contra corrida.

## 7. Swagger e contrato de erros

Abra <http://localhost:8080/swagger-ui/index.html> e mostre:

- autenticação Bearer;
- header obrigatório `X-Tenant-ID` nos endpoints de Beneficiário;
- contrato formal de `X-Tenant-ID`: obrigatório, string, máximo de 64 caracteres, regex e exemplo `unimed-curitiba`;
- paginação, filtros e ordenação;
- DTOs de Beneficiário sem `tenantId`;
- exemplos `application/problem+json` com `code`, `correlationId` e `fieldErrors`.

## 8. Testes — encerramento

Mostre rapidamente os comandos, sem esperar a suíte completa durante a apresentação:

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd verify -Pintegration
```

```bash
cd frontend
npm run lint
npm run test:unit
npm run build
```

Explique que a integração inicia seu próprio Oracle Free, aplica as migrations reais e prova leitura, update e delete cross-tenant negativos.

## Perguntas técnicas prováveis

### Por que coluna `tenant_id`?

Eu escolhi shared database/shared schema porque entrega uma operação simples e uma única sequência de migrations. Compensei o isolamento lógico com contexto validado, queries tenant-safe, constraints de integridade e testes cross-tenant com Oracle real.

### Por que não schema por tenant?

Para este escopo, provisionamento e migrations por schema adicionariam complexidade sem benefício proporcional. Eu avaliaria essa opção se a fronteira de isolamento exigida fosse maior.

### Por que não banco por tenant?

Banco por tenant maximiza isolamento, mas multiplica conexões, credenciais, backups, observabilidade e atualizações. Eu o reservaria para requisitos regulatórios ou clientes com isolamento extremo.

### Como evita vazamento?

O tenant vem de um filtro que cruza `X-Tenant-ID`, claims do JWT e tenant ativo. O service usa o `TenantContext`, o repository consulta por tenant e testes com Oracle provam que IDs de outro tenant não podem ser lidos nem alterados.

### Por que `X-Tenant-ID`?

Ele permite trocar o contexto sem emitir outro token. O header apenas seleciona; nunca concede acesso.

### Por que JWT?

O JWT torna a autenticação stateless e carrega roles e tenants autorizados. Mantive expiração curta e documentei a limitação do snapshot.

### O que acontece se o vínculo for revogado?

O token atual pode manter a role ou o tenant por até 3600 segundos. Um tenant desativado é bloqueado imediatamente. Em produção eu avaliaria token version, denylist, introspecção ou revalidação seletiva.

### Por que Oracle?

Eu escolhi Oracle mesmo não sendo obrigatório porque, durante a apresentação do desafio, o time comentou que esse é o banco utilizado no ambiente-alvo. Então preferi reduzir a distância entre a solução demonstrada e o contexto tecnológico real da vaga.

A estratégia multitenant, porém, não depende de Oracle; banco e estratégia de isolamento são decisões independentes.

### Por que Flyway?

Eu quis schema versionado e reproduzível. Flyway aplica V1 e V2 automaticamente; Hibernate apenas valida e nunca cria as tabelas.

### Como trata concorrência?

As entidades usam `@Version`. O cliente devolve a versão lida, a aplicação compara e o Hibernate ainda protege a corrida real no flush; conflito vira 409 `STALE_RESOURCE`.

### Como funcionaria com 20 milhões de Beneficiários?

Eu mediria planos Oracle e distribuição por tenant antes de otimizar. Avaliaria particionamento, índices com tenant como prefixo, keyset pagination, fetch size, arquivamento e observabilidade por tenant.

### O que mudaria em produção?

Eu removeria defaults de segredo, integraria um IdP, adicionaria issuer/audience, rotação e revogação, restringiria Swagger, reforçaria observabilidade e consideraria cookies HttpOnly conforme a arquitetura.

### Onde estão os maiores riscos?

Os maiores riscos são uma consulta futura sem tenant, a janela de revogação do JWT e pressão de escala nas tabelas compartilhadas.

Por isso o isolamento é reforçado no filtro, no `TenantContext`, no service, nos repositories tenant-safe e nos testes cross-tenant. O banco reforça integridade e unicidade; uma barreira adicional de autorização no banco, como Row-Level Security, seria uma possível evolução.
