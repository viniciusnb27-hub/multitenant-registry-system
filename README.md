# Multitenant Registry System

[![CI](https://github.com/viniciusnb27-hub/multitenant-registry-system/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/viniciusnb27-hub/multitenant-registry-system/actions/workflows/ci.yml?query=branch%3Amaster)

## Visão geral

Aplicação full-stack para cadastro global de Pessoas e gestão de Beneficiários isolados por tenant. O backend é uma API Java/Spring Boot, o frontend é uma SPA Vue 3 e os dados ficam em Oracle Database Free. Todo o ambiente, incluindo migrations e dados de demonstração, sobe com um único comando Docker Compose.

Pessoa é um registro global. Beneficiário é o vínculo dessa Pessoa com um tenant: a mesma Pessoa pode ser Beneficiária em mais de um tenant, mas os dados de um tenant nunca podem ser consultados ou alterados por outro.

## Funcionalidades

### Pessoas

- CRUD global, sem vínculo com tenant;
- listagem paginada, filtros por nome e CPF e ordenação controlada;
- CPF formatado ou sem formatação, validado e persistido com 11 dígitos;
- unicidade global de CPF;
- data de nascimento não futura e email opcional validado;
- concorrência otimista por versão;
- exclusão bloqueada quando a Pessoa está vinculada a um Beneficiário.

Qualquer usuário autenticado pode consultar Pessoas. Somente `GLOBAL_ADMIN` pode criar, editar ou excluir.

### Beneficiários

- CRUD sempre associado ao tenant ativo;
- listagem paginada e filtros por nome da Pessoa, status e matrícula;
- matrícula normalizada com `trim` e uppercase;
- matrícula única dentro do tenant, mas permitida em tenants diferentes;
- tipos `TITULAR` e `DEPENDENTE` e status `ATIVO` e `INATIVO`;
- data de adesão opcional e não futura;
- concorrência otimista por versão;
- resposta com resumo da Pessoa, sem expor `tenantId` e sem N+1 evidente na listagem.

Somente `TENANT_OPERATOR`, com acesso ao tenant selecionado, pode operar Beneficiários.

### Segurança e experiência

- autenticação por usuário e senha com BCrypt de custo 12;
- JWT HS256 com validade máxima de 3.600 segundos;
- autorização por roles e tenants presentes no token;
- seleção explícita pelo header `X-Tenant-ID`;
- respostas padronizadas para autenticação, autorização, validação e conflitos;
- seletor de tenant no frontend, com seleção automática quando existe apenas um;
- loading, estados vazios, confirmação de exclusão e erros por campo;
- Swagger/OpenAPI e `X-Correlation-ID` no header de todas as respostas.

## Diferenciais implementados

Os diferenciais sugeridos pelo desafio foram tratados como requisitos de qualidade e estão demonstráveis na aplicação:

- **OpenAPI/Swagger:** contrato navegável da API, com autenticação Bearer, schemas, paginação, filtros, respostas e o header multitenant formalmente documentados;
- **Problem Details:** erros padronizados como `application/problem+json`, com códigos estáveis, erros por campo e correlação, sem expor detalhes internos;
- **Flyway:** schema e dados de demonstração criados automaticamente por migrations versionadas, enquanto o Hibernate apenas valida a estrutura;
- **autenticação JWT:** login com BCrypt, emissão e validação de JWT, autorização por roles e seleção de tenant limitada pelos tenants permitidos no token.

## Arquitetura

```mermaid
flowchart LR
    U["Navegador"] -->|"HTTP :8081"| F["Nginx + SPA Vue 3"]
    U -.->|"Bearer JWT + X-Tenant-ID"| F
    F -->|"proxy /api, preservando o path"| B["Spring Boot :8080"]

    subgraph Backend
        B --> S["Spring Security + TenantContext"]
        S --> A["Controllers e Services"]
        M["Flyway V1/V2"]
    end

    A -->|"JPA / JDBC"| O[("Oracle Free<br/>shared database / shared schema")]
    M -->|"migrate no startup"| O
    B -.->|"emite e valida"| J["JWT HS256<br/>roles + tenantIds"]
```

O Nginx serve a SPA e encaminha `/api` para o backend sem remover ou duplicar o prefixo. No startup, o backend aguarda o Oracle ficar saudável, o Flyway aplica as migrations e o Hibernate apenas valida o schema. O frontend só inicia depois que o healthcheck real do backend responde com sucesso.

## Tecnologias

| Camada | Tecnologias |
| --- | --- |
| Backend | Java 17, Spring Boot 4.1.0, Maven Wrapper 3.9.16, Spring MVC, Spring Data JPA, Spring Security, OAuth2 Resource Server/Jose |
| Banco | Oracle Database Free `23.26.2-slim`, Oracle JDBC, Flyway |
| API | JWT HS256, Bean Validation, Problem Details, springdoc-openapi 3.1.0 |
| Frontend | Vue 3.5, TypeScript 6.0, Vite 8.2, Pinia 4.0, Vue Router 5.2, Axios 1.19 |
| Testes | JUnit, Mockito, Spring MVC Test, Testcontainers Oracle Free 2.0.5, Vitest 4.1, Vue Test Utils |
| Runtime | Docker Compose, Eclipse Temurin 17.0.16 JRE, Node 22.23.2 no build e Nginx 1.28.2 no runtime |

## Modelo de domínio

```mermaid
erDiagram
    TENANT {
        string id PK
        string nome
        boolean ativo
        timestamp created_at
        timestamp updated_at
    }

    APP_USER {
        long id PK
        string nome
        string username UK
        string password_hash
        boolean ativo
    }

    APP_USER_ROLE {
        long app_user_id PK
        string role_name PK
    }

    APP_USER_TENANT {
        long app_user_id PK
        string tenant_id PK
    }

    PESSOA {
        long id PK
        string nome
        string cpf UK
        date data_nascimento
        string email
        long version
    }

    BENEFICIARIO {
        long id PK
        long pessoa_id FK
        string tenant_id FK
        string matricula
        string tipo
        string status
        date data_adesao
        long version
    }

    APP_USER ||--o{ APP_USER_ROLE : possui
    APP_USER ||--o{ APP_USER_TENANT : acessa
    TENANT ||--o{ APP_USER_TENANT : autoriza
    TENANT ||--o{ BENEFICIARIO : agrupa
    PESSOA ||--o{ BENEFICIARIO : vincula
```

Não existe `tenant_id` em `PESSOA`. Em `BENEFICIARIO`, o vínculo com tenant é obrigatório e imutável; a constraint `(tenant_id, matricula)` é a garantia final de unicidade. Não há unicidade artificial em `(pessoa_id, tenant_id)`, pois essa restrição não faz parte das premissas do desafio.

Outras premissas de negócio:

- Tenant e usuário não possuem CRUD público neste escopo; são provisionados pelo seed;
- uma Pessoa pode estar vinculada a Beneficiários de vários tenants;
- recursos cross-tenant são indistinguíveis de recursos inexistentes;
- o frontend melhora a experiência, mas a autoridade de segurança permanece no backend.

## Estratégia multitenant

A estratégia escolhida é **shared database + shared schema + discriminator column**. Todos os tenants compartilham a instância Oracle e o schema, enquanto `beneficiario.tenant_id` define a propriedade de cada registro.

Essa escolha mantém uma única sequência de migrations, reduz o overhead operacional e torna a execução por Docker simples para o escopo do desafio. O custo é um isolamento lógico, não físico: uma consulta implementada sem disciplina poderia ampliar o impacto de uma falha.

### Fluxo de seleção e autorização

1. O usuário autentica e recebe um JWT com `userId`, `username`, `roles` e `tenantIds`, além de `sub`, `iat` e `exp`.
2. O frontend carrega apenas os tenants ativos autorizados pelo backend.
3. O usuário seleciona um deles; com apenas um tenant, a seleção é automática.
4. O frontend envia `X-Tenant-ID` somente para `/api/v1/beneficiarios` e seus subpaths.
5. O backend valida formato, presença nas claims do JWT e atividade atual do tenant.
6. O tenant validado é colocado em `TenantContext` durante a requisição e removido em `finally`.
7. O service obtém o tenant exclusivamente desse contexto e o repository consulta por tenant desde o banco.

O header seleciona um tenant, mas **não concede acesso**. As respostas relevantes são:

| Situação | HTTP | `code` |
| --- | ---: | --- |
| Header ausente | 400 | `TENANT_REQUIRED` |
| Header malformado, múltiplo ou acima de 64 caracteres | 400 | `INVALID_TENANT` |
| Tenant fora do JWT, inexistente ou inativo | 403 | `TENANT_ACCESS_DENIED` |
| ID inexistente ou pertencente a outro tenant | 404 | `BENEFICIARY_NOT_FOUND` |

### Defesa em profundidade

- DTOs de Beneficiário não aceitam nem retornam `tenantId`;
- propriedades desconhecidas no JSON são rejeitadas;
- leitura, update e delete usam `id + tenantId`;
- listagens incluem `tenantId` na consulta JPQL;
- o repository de Beneficiário não expõe `findAll`, `findById` ou `deleteById` genéricos;
- o único acesso global é `existsByPessoaId`, usado para proteger a exclusão de Pessoa;
- constraints e índices Oracle reforçam integridade e acesso por tenant;
- testes com Oracle real cobrem não leitura, não alteração e não exclusão cross-tenant;
- um recurso de outro tenant sempre retorna o mesmo 404 de um ID inexistente.

### Trade-offs e alternativas

O modelo compartilhado tem maior blast radius, tabelas que crescem para todos os tenants e risco de noisy neighbor. As mitigações atuais são contexto centralizado, queries explicitamente escopadas, paginação limitada, índices com tenant, constraints e testes de isolamento.

As alternativas consideradas foram:

- **schema por tenant:** reforça o isolamento lógico, mas multiplica migrations, provisionamento e manutenção;
- **banco por tenant:** oferece o maior isolamento, com custo maior de infraestrutura, pools, observabilidade e migrations distribuídas;
- **Row-Level Security:** possível evolução para reforçar a barreira no banco, sem substituir a autorização da aplicação.

Em ambiente regulatório ou com exigência de isolamento extremo, schema ou banco por tenant devem ser reavaliados.

## Autenticação e autorização

A senha é comparada com hash BCrypt e nunca é devolvida. O login emite JWT HS256; o backend é stateless e processa o token como OAuth2 Resource Server.

| Role | Permissões |
| --- | --- |
| `GLOBAL_ADMIN` | Consulta e CRUD de Pessoas globais |
| `TENANT_OPERATOR` | Consulta de Pessoas e CRUD de Beneficiários nos tenants autorizados |

Um usuário pode possuir ambas as roles. Esconder menus ou botões no Vue não substitui a proteção na `SecurityFilterChain` e nos services.

### Snapshot do JWT

Roles e vínculos com tenants são um snapshot do momento do login. A validade configurável tem limite máximo de **3.600 segundos**. Se uma role ou vínculo usuário-tenant for removido, o token já emitido pode manter esse acesso até expirar ou até um novo login. Um tenant inativado, por outro lado, é bloqueado imediatamente porque sua atividade é consultada no banco a cada operação tenant-scoped.

Para revogação imediata em produção, seriam opções tokens mais curtos, refresh token com rotação, `tokenVersion`, denylist ou introspecção/revalidação no banco.

## Como executar

### Pré-requisitos

A execução completa exige somente:

- Docker;
- Docker Compose.

Java, Maven, Node, npm, Oracle, Flyway e Nginx não precisam estar instalados na máquina para o fluxo abaixo.

### Subida com um comando

```bash
git clone https://github.com/viniciusnb27-hub/multitenant-registry-system.git
cd multitenant-registry-system
docker compose up --build
```

No primeiro boot, aguarde o Oracle inicializar e os três serviços ficarem saudáveis. Não há criação manual de usuário, schema ou seed.

| Recurso | URL |
| --- | --- |
| Frontend | http://localhost:8081 |
| Backend | http://localhost:8080 |
| Health | http://localhost:8080/actuator/health |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Oracle | `localhost:1521/FREEPDB1` |

Para acompanhar ou encerrar:

```bash
docker compose ps
docker compose logs -f backend frontend
docker compose down
```

`docker compose down` remove os containers e preserva o volume do Oracle.

### Personalização opcional

O arquivo `.env.example` documenta os overrides. Não é necessário copiá-lo: o Compose possui defaults exclusivamente demonstrativos.

| Variável | Default de demonstração |
| --- | --- |
| `ORACLE_PASSWORD` | `Oracle123` |
| `DB_USERNAME` | `multitenant` |
| `DB_PASSWORD` | `Multitenant123` |
| `JWT_SECRET` | `demo-only-jwt-secret-change-me-32-bytes-minimum` |
| `JWT_EXPIRATION` | `3600` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:8081,http://localhost:5173` |

Dentro da rede Docker, o backend usa `jdbc:oracle:thin:@oracle:1521/FREEPDB1`. Os valores acima não são apropriados para produção.

## Credenciais de demonstração

| Usuário | Senha | Roles | Tenants |
| --- | --- | --- | --- |
| `admin` | `Admin@123` | `GLOBAL_ADMIN`, `TENANT_OPERATOR` | Curitiba, Florianópolis e Joinville |
| `osvaldo` | `Osvaldo@123` | `TENANT_OPERATOR` | Curitiba e Florianópolis |
| `fabricio` | `Fabricio@123` | `TENANT_OPERATOR` | Curitiba |
| `daniela` | `Daniela@123` | `GLOBAL_ADMIN` | Nenhum |

Essas credenciais e os segredos padrão do Compose existem exclusivamente para avaliação e desenvolvimento local. O banco armazena apenas os hashes BCrypt das senhas.

O seed limpo contém 3 tenants, 4 usuários, 24 Pessoas e 42 Beneficiários. Ele inclui uma Pessoa compartilhada entre tenants e a matrícula `ABC-123` em tenants diferentes.

## Como utilizar

1. Acesse http://localhost:8081 e faça login com uma conta de demonstração.
2. Abra **Pessoas** para consultar o cadastro global. As ações de escrita aparecem apenas para `GLOBAL_ADMIN`.
3. Com zero tenants, como Daniela, o módulo de Beneficiários não é exibido.
4. Com um tenant, como Fabrício, Curitiba é selecionado automaticamente.
5. Com vários tenants, como Osvaldo ou admin, use o seletor no topo.
6. Ao trocar de tenant, a tela de Beneficiários limpa os dados anteriores, cancela requisições pendentes e ignora respostas obsoletas antes de recarregar.
7. O logout remove token, usuário e tenant ativo da sessão do navegador.

O frontend guarda token e tenant ativo em `sessionStorage`. A senha não é persistida, o token não é escrito em logs e `X-Tenant-ID` não é enviado para endpoints globais. O tenant salvo só volta a ser usado depois de ser revalidado contra a lista retornada pelo backend.

## API e Swagger

Endpoints públicos:

- `POST /api/v1/auth/login`;
- `GET /actuator/health`;
- `/v3/api-docs/**` e `/swagger-ui/**`.

Endpoints autenticados:

| Método | Endpoint | Escopo |
| --- | --- | --- |
| `GET` | `/api/v1/auth/me` | Dados do usuário autenticado |
| `GET` | `/api/v1/tenants` | Tenants ativos autorizados pelo JWT |
| `POST` | `/api/v1/pessoas` | `GLOBAL_ADMIN` |
| `GET` | `/api/v1/pessoas` | Qualquer autenticado |
| `GET` | `/api/v1/pessoas/{id}` | Qualquer autenticado |
| `PUT` | `/api/v1/pessoas/{id}` | `GLOBAL_ADMIN` |
| `DELETE` | `/api/v1/pessoas/{id}` | `GLOBAL_ADMIN` |
| `POST` | `/api/v1/beneficiarios` | `TENANT_OPERATOR` + `X-Tenant-ID` |
| `GET` | `/api/v1/beneficiarios` | `TENANT_OPERATOR` + `X-Tenant-ID` |
| `GET` | `/api/v1/beneficiarios/{id}` | `TENANT_OPERATOR` + `X-Tenant-ID` |
| `PUT` | `/api/v1/beneficiarios/{id}` | `TENANT_OPERATOR` + `X-Tenant-ID` |
| `DELETE` | `/api/v1/beneficiarios/{id}` | `TENANT_OPERATOR` + `X-Tenant-ID` |

### Contrato de `X-Tenant-ID`

O header é obrigatório somente nas cinco operações de Beneficiário e não faz parte do contrato dos endpoints globais de Pessoa, autenticação ou consulta de tenants. Seu contrato formal no OpenAPI é:

```yaml
name: X-Tenant-ID
in: header
required: true
description: >-
  Identificador do tenant ativo. O header seleciona o tenant da operação,
  mas a autorização depende dos tenants permitidos no JWT do usuário.
schema:
  type: string
  maxLength: 64
  pattern: '^[a-z0-9]+(?:-[a-z0-9]+)*$'
example: unimed-curitiba
```

O `X-Tenant-ID` seleciona o contexto ativo da operação; ele não concede autorização. O backend somente aceita um tenant que esteja entre os permitidos pelo JWT do usuário e que permaneça ativo no banco.

### Login

```http
POST /api/v1/auth/login HTTP/1.1
Host: localhost:8080
Content-Type: application/json

{
  "username": "osvaldo",
  "password": "Osvaldo@123"
}
```

Resposta abreviada:

```json
{
  "accessToken": "<token>",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": 2,
    "nome": "Osvaldo",
    "username": "osvaldo",
    "roles": ["TENANT_OPERATOR"],
    "tenants": [
      { "id": "unimed-curitiba", "nome": "Unimed Curitiba" },
      { "id": "unimed-florianopolis", "nome": "Unimed Florianópolis" }
    ]
  }
}
```

### Requisição tenant-scoped

```http
GET /api/v1/beneficiarios?page=0&size=20&status=ATIVO&sort=nome,asc HTTP/1.1
Host: localhost:8080
Authorization: Bearer <token>
X-Tenant-ID: unimed-curitiba
```

Selecionar um tenant não autorizado retorna `403 TENANT_ACCESS_DENIED`. Consultar um ID de outro tenant retorna `404 BENEFICIARY_NOT_FOUND`, sem revelar que o registro existe.

Há exemplos adicionais em [`docs/requests.http`](docs/requests.http) e um roteiro guiado em [`docs/DEMO.md`](docs/DEMO.md).

### Paginação, filtros e ordenação

As listagens usam `page`, `size` e `sort`. O índice começa em zero, o default é `page=0&size=20&sort=nome,asc` e `size` aceita de 1 a 100. O formato de ordenação é `sort=campo,direção`; uma direção ausente assume `asc`. Toda ordenação recebe `id ASC` como segundo critério para permanecer determinística.

| Recurso | Filtros | Campos de ordenação |
| --- | --- | --- |
| Pessoas | `nome` (substring, case-insensitive), `cpf` (trecho normalizado) | `nome`, `cpf`, `createdAt` |
| Beneficiários | `nome` (substring, case-insensitive), `status`, `matricula` (trecho normalizado) | `nome`, `matricula`, `status`, `dataAdesao`, `createdAt` |

A resposta nunca expõe `Page` ou entidade JPA diretamente:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

## Tratamento de erros

A API responde erros como `application/problem+json`, sem SQL, nomes de constraints ou stack trace para o cliente. O `X-Correlation-ID` aparece no header das respostas: um valor válido recebido é propagado e, se estiver ausente ou inválido, o backend gera outro. Nas respostas Problem Details, o mesmo identificador também aparece no campo `correlationId` do corpo.

```json
{
  "type": "urn:problem:stale-resource",
  "title": "Recurso desatualizado",
  "status": 409,
  "detail": "O recurso foi alterado por outra operação. Recarregue os dados e tente novamente.",
  "instance": "/api/v1/pessoas/1",
  "code": "STALE_RESOURCE",
  "timestamp": "2026-08-18T12:00:00Z",
  "correlationId": "abc-123"
}
```

Erros de validação acrescentam `fieldErrors`. Entre os códigos de domínio estão `PERSON_NOT_FOUND`, `PERSON_IN_USE`, `CPF_ALREADY_EXISTS`, `BENEFICIARY_NOT_FOUND`, `MATRICULA_ALREADY_EXISTS` e `STALE_RESOURCE`. Erros de autenticação e autorização também seguem o mesmo formato.

## Concorrência otimista

Pessoa e Beneficiário possuem `@Version`. O fluxo é:

1. o cliente lê o recurso e recebe `version=N`;
2. no `PUT`, envia essa mesma versão;
3. o service compara a versão enviada com a versão carregada;
4. versão divergente retorna `409 STALE_RESOURCE`;
5. o Hibernate ainda protege a corrida entre a validação e o `flush` no banco;
6. uma atualização bem-sucedida retorna `version=N+1`.

Essa combinação evita *lost updates*: um cliente não sobrescreve silenciosamente uma alteração confirmada por outro.

## Banco e migrations

As migrations são a única fonte de criação e evolução do schema:

- `backend/src/main/resources/db/migration/V1__create_schema.sql`: sequências, tabelas, PKs, FKs, checks, uniques e índices;
- `backend/src/main/resources/db/migration/V2__seed_demo_data.sql`: tenants, usuários, roles, vínculos, Pessoas e Beneficiários demonstrativos.

O Flyway roda automaticamente na inicialização do backend. Depois, o Hibernate usa `ddl-auto=validate`; ele não cria nem atualiza tabelas. Os índices incluem `pessoa.nome`, `beneficiario.tenant_id`, `(tenant_id, status)` e `beneficiario.pessoa_id`.

Oracle não era obrigatório no desafio. Ele foi escolhido porque o time mencionou que esse é o banco utilizado no ambiente-alvo, aproximando a implementação do contexto real em que a solução seria avaliada e operada. A estratégia multitenant permanece independente dessa escolha: shared database, shared schema e coluna discriminadora podem ser aplicados com outro banco relacional compatível.

## Testes e qualidade

Última execução completa:

- backend unitário/MVC: `198` testes;
- backend com Oracle Testcontainers: `19` testes de integração;
- frontend: `89` testes.

Os testes unitários e MVC do backend não dependem do Oracle do Compose. O perfil `integration` inicia Oracle Free via Testcontainers, aplica as migrations reais e cobre constraints, concorrência, filtros, paginação e isolamento cross-tenant. No frontend, Vitest cobre sessão, interceptors, stores, roteamento, formulários, filtros e proteção contra respostas obsoletas.

### Backend local

Pré-requisitos: JDK 17 e Docker para o perfil de integração. Maven não precisa estar instalado, pois o projeto usa Wrapper.

Windows:

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd verify -Pintegration
```

Linux/macOS:

```bash
cd backend
./mvnw clean test
./mvnw verify -Pintegration
```

### Frontend local

Pré-requisitos: Node `22.23.2` — compatível com `>=22.22.2` — e npm `>=10`.

```bash
cd frontend
npm ci
npm run lint
npm run test:unit
npm run build
npm audit
```

O workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml) acompanha `push` e `pull_request` da branch `master`. Ele separa testes unitários/MVC, integração Oracle, qualidade/build do frontend e validação do Compose. O badge no topo aponta para esse workflow.

## Estrutura do projeto

```text
.
├── backend/
│   ├── src/main/java/br/com/desafio/multitenant/
│   │   ├── auth/           # login, usuário, JWT e handlers de segurança
│   │   ├── tenant/         # tenants autorizados, filtro e TenantContext
│   │   ├── pessoa/         # domínio e CRUD global de Pessoa
│   │   ├── beneficiario/   # domínio e CRUD tenant-scoped
│   │   └── shared/         # auditoria, segurança, erros, paginação e web
│   ├── src/main/resources/db/migration/
│   ├── Dockerfile
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── api/            # cliente Axios e contratos HTTP
│   │   ├── components/     # formulários e componentes reutilizáveis
│   │   ├── stores/         # sessão e tenant ativo
│   │   ├── views/          # login, Pessoas e Beneficiários
│   │   └── router/         # guards de autenticação e roles
│   ├── Dockerfile
│   └── nginx.conf
├── docs/
│   ├── adr/
│   ├── DEMO.md
│   └── requests.http
├── compose.yaml
└── README.md
```

Controllers dependem de services, services definem transações e repositories permanecem na infraestrutura. As respostas HTTP usam DTOs; entidades JPA não saem dos controllers.

## Decisões arquiteturais

As principais decisões e suas consequências estão registradas em:

- [ADR 001 — Multitenancy por coluna discriminadora](docs/adr/001-multitenancy-discriminator-column.md);
- [ADR 002 — Seleção por header e autorização por JWT](docs/adr/002-tenant-selection-header-and-jwt.md);
- [ADR 003 — Oracle, Flyway e gestão do schema](docs/adr/003-oracle-flyway-and-schema-management.md).

Além do isolamento multitenant, o projeto adota mapeamento manual de DTOs, services transacionais, leitura com `readOnly=true`, repositórios específicos em vez de CRUD genérico e paginação obrigatória com limite de 100.

## Limitações conhecidas

- JWT é um snapshot de autorização por até 3.600 segundos e não possui revogação imediata;
- `sessionStorage` reduz a persistência entre sessões do navegador, mas continua acessível a JavaScript em caso de XSS;
- a paginação é por offset, menos eficiente em páginas muito profundas;
- buscas por substring e case-insensitive podem perder eficiência em volumes muito altos;
- o startup do Oracle Testcontainer é mais pesado que o de bancos menores;
- Swagger/OpenAPI estão públicos na configuração atual;
- shared schema oferece isolamento lógico, não físico;
- credenciais e segredo padrão do Docker são exclusivamente demonstrativos.

Esses limites são conscientes para manter a solução executável e proporcional ao desafio.

## Escala

Com dezenas de milhões de Beneficiários, eu avaliaria particionamento por tenant, índices com tenant como prefixo, planos de execução Oracle, keyset pagination para páginas profundas, ajuste de fetch size JDBC, caching seletivo, arquivamento e observabilidade segmentada por tenant. Réplicas de leitura dependeriam das capacidades e requisitos da arquitetura escolhida.

## O que eu faria com mais tempo

Com mais tempo, as prioridades seriam:

- integrar um IdP/SSO e validar `issuer` e `audience`;
- adicionar refresh token com rotação, revogação e rotação de segredo;
- avaliar cookies `HttpOnly` conforme a arquitetura e fortalecer a proteção contra XSS;
- estudar Row-Level Security como defesa adicional no banco;
- introduzir métricas, tracing e alertas por tenant;
- avaliar partitioning e keyset pagination com dados representativos;
- adicionar testes E2E reais em navegador;
- refinar o design visual, acessibilidade e internacionalização;
- manter a integração Oracle completa em CI conforme custo e estabilidade observados.

## Como resetar o ambiente

Para apenas parar e remover os containers, preservando os dados:

```bash
docker compose down
```

Para recriar completamente o banco demonstrativo:

```bash
docker compose down -v
docker compose up --build
```

> **Atenção:** `docker compose down -v` remove o volume `oracle-data` e apaga todos os dados locais. No próximo `up`, o Oracle é criado do zero e o Flyway reaplica V1 e V2 automaticamente.
