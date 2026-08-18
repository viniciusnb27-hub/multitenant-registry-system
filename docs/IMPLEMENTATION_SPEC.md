# Especificação de implementação — Desafio Full-Stack Multitenant

## 1. Objetivo e contexto

Construir uma aplicação full stack que demonstre autenticação, autorização e isolamento lógico entre tenants em um banco Oracle compartilhado. O repositório está organizado como monorepo: o backend Maven fica em backend/, o frontend Vue em frontend/, as migrations em backend/src/main/resources/db/migration e a orquestração do banco no compose.yaml da raiz.

Condições fixas:

- Java 17.
- Spring Boot 4.1.0.
- Package base final br.com.desafio.multitenant.
- Oracle Database Free.
- Maven no backend.
- O Oracle existente no compose.yaml deve ser preservado.
- Não trocar Java, Spring Boot ou Oracle.
- Não usar Hibernate para criar ou atualizar o schema.
- Não executar docker compose down -v.
- Não realizar alterações destrutivas.

## 2. Decisões arquiteturais fechadas

| Assunto | Decisão |
| --- | --- |
| Backend | Java 17, Spring Boot 4.1.0 e Maven |
| Banco | Oracle Database Free em container |
| Migrations | Flyway |
| Frontend | Vue 3, TypeScript, Vite, Pinia, Vue Router e Axios |
| Multitenancy | Banco compartilhado, schema compartilhado e coluna discriminadora tenant_id |
| Identificação do tenant | Header X-Tenant-ID |
| Autorização do tenant | O header seleciona o tenant; o JWT informa os tenants acessíveis |
| Autenticação | Spring Security, usuário/senha, BCrypt e JWT |
| Documentação | OpenAPI com Swagger UI |
| Erros | ProblemDetail, application/problem+json e erros de campo |
| Testes | JUnit, Mockito, Spring MVC e Testcontainers com Oracle Free |
| Entrega | Oracle, backend e frontend iniciados por docker compose up --build |
| Estrutura | Monorepo com backend em backend/, frontend em frontend/, migrations no backend e infraestrutura Oracle no compose.yaml |

## 3. Invariantes

O código nunca pode violar as seguintes regras:

1. Pessoa é global e não possui tenantId.
2. Beneficiário pertence sempre a exatamente um tenant.
3. Nenhum DTO de criação ou atualização de Beneficiário possui tenantId.
4. O backend nunca confia em tenant vindo no corpo da requisição.
5. X-Tenant-ID apenas seleciona um tenant autorizado nas claims do JWT.
6. Toda leitura por ID de Beneficiário usa id + tenantId.
7. Toda listagem de Beneficiário inclui tenantId no SQL ou JPQL executado.
8. Update e delete de Beneficiário carregam o registro por id + tenantId.
9. Um recurso de outro tenant parece inexistente e retorna 404.
10. Um usuário que seleciona tenant não autorizado recebe 403.
11. A ausência de X-Tenant-ID em endpoints de Beneficiário retorna 400 com código explícito.
12. findAll() e findById() sem escopo de tenant são proibidos no fluxo de Beneficiário.
13. O frontend melhora a experiência, mas nunca é a autoridade de segurança.
14. As migrations são a única fonte do schema; Hibernate usa ddl-auto: validate.
15. Entidades JPA nunca são retornadas diretamente pelos controllers.
16. Toda atualização usa concorrência otimista com @Version.
17. Erros de banco são traduzidos para respostas de domínio e nunca expõem stack trace nem resultam em HTTP 500 genérico.
18. Toda listagem é paginada e o tamanho máximo de página é 100.

## 4. Modelo de dados

### 4.1 Tenant

Tabela tenant:

- id: VARCHAR2(64), identificador legível, como unimed-curitiba.
- nome: obrigatório.
- ativo: obrigatório.
- created_at.
- updated_at.

Não haverá CRUD público de Tenant. Os tenants são criados pelo seed.

### 4.2 Usuário

Tabela app_user:

- id: Long.
- nome.
- username: único.
- password_hash.
- ativo.
- created_at.
- updated_at.

Tabelas associativas:

- app_user_role: roles GLOBAL_ADMIN ou TENANT_OPERATOR.
- app_user_tenant: vínculos entre usuários e tenants permitidos.

### 4.3 Pessoa global

Tabela pessoa:

- id: Long.
- nome: obrigatório, de 2 a 150 caracteres.
- cpf: obrigatório, exatamente 11 dígitos persistidos e único globalmente.
- data_nascimento: opcional e não futura.
- email: opcional e válido.
- version: controle de concorrência otimista.
- created_at.
- updated_at.

Regras:

- Aceitar CPF formatado ou sem formatação.
- Normalizar CPF para apenas números antes de persistir.
- Validar os dígitos verificadores.
- CPF duplicado retorna 409.
- Pessoa referenciada por Beneficiário não pode ser excluída e retorna 409.
- Qualquer usuário autenticado pode consultar Pessoas.
- Somente GLOBAL_ADMIN pode criar, editar ou excluir Pessoas.

### 4.4 Beneficiário por tenant

Tabela beneficiario:

- id: Long.
- pessoa_id: FK para Pessoa global.
- tenant_id: FK para Tenant.
- matricula: obrigatória e única dentro do tenant.
- tipo: TITULAR ou DEPENDENTE.
- status: ATIVO ou INATIVO.
- data_adesao: opcional e não futura.
- version: controle de concorrência otimista.
- created_at.
- updated_at.

Regras:

- A Pessoa informada deve existir.
- O Tenant vem exclusivamente do contexto validado da requisição.
- Normalizar matrícula com trim e uppercase.
- Matrícula repetida no mesmo tenant retorna 409.
- A mesma matrícula pode existir em tenants diferentes.
- A mesma Pessoa pode ser Beneficiário em tenants diferentes.
- Não criar unicidade adicional entre pessoa_id e tenant_id.
- Somente usuários com TENANT_OPERATOR e acesso ao tenant ativo podem operar Beneficiários.

### 4.5 Índices e constraints obrigatórios

- Unique em pessoa.cpf.
- Unique composto em beneficiario (tenant_id, matricula).
- Índice em beneficiario.tenant_id.
- Índice composto em beneficiario (tenant_id, status).
- Índice em beneficiario.pessoa_id.
- Índice em pessoa.nome.
- Checks dos enums e campos obrigatórios no banco.
- Toda consulta de Beneficiário começa logicamente pelo filtro de tenant.

## 5. Estratégia multitenant

Usar shared database/shared schema com discriminator column.

Motivos:

- Simplicidade operacional adequada ao escopo.
- Uma única instância Oracle.
- Uma única sequência de migrations.
- Menor consumo de recursos.
- Ambiente simples de executar via Docker.
- Bom equilíbrio entre simplicidade e demonstração de isolamento.

Trade-offs a documentar:

- Isolamento lógico, não físico.
- Um erro de implementação pode causar vazamento de dados.
- Maior blast radius em caso de falha.
- Possível efeito de noisy neighbor.
- A tabela de Beneficiários cresce para todos os tenants.

Mitigações obrigatórias:

- Tenant validado contra o JWT.
- Contexto de tenant centralizado.
- Queries explicitamente escopadas.
- Repository de aplicação expondo somente métodos tenant-safe.
- Constraints e índices no banco.
- Testes automatizados de isolamento.
- DTOs sem tenantId.
- Paginação obrigatória e limitada.
- Retorno 404 para recursos de outro tenant.

Alternativas que devem constar no README:

- Schema por tenant: maior isolamento, com migrations e provisionamento mais complexos.
- Banco por tenant: isolamento máximo, com maior custo e complexidade operacional.
- Row-Level Security: evolução possível para reforçar o isolamento no próprio banco.
- Em dezenas de milhões de registros: avaliar particionamento, keyset pagination e arquivamento.

## 6. Estrutura e regras de código

Estrutura de packages:

~~~text
br.com.desafio.multitenant
├── MultitenantApiApplication
├── shared
│   ├── audit
│   ├── config
│   ├── error
│   ├── pagination
│   └── web
├── auth
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── tenant
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── pessoa
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
└── beneficiario
    ├── api
    ├── application
    ├── domain
    └── infrastructure
~~~

Regras:

- Controllers dependem de services, nunca diretamente de repositories.
- Services controlam as transações.
- Consultas usam @Transactional(readOnly = true).
- DTOs podem ser Java records.
- O mapeamento é manual.
- Não usar @Data em entidades JPA.
- Usar injeção por construtor.
- Evitar relacionamentos bidirecionais desnecessários.
- Não criar abstrações genéricas de CRUD.
- Não deixar TODO, métodos vazios ou implementações fictícias.
- Configurar Jackson para rejeitar propriedades desconhecidas; enviar tenantId em DTO que não o declare deve gerar 400.

## 7. Migrations e seed

Criar:

~~~text
backend/src/main/resources/db/migration/
├── V1__create_schema.sql
└── V2__seed_demo_data.sql
~~~

### 7.1 V1 — schema

Criar, em sintaxe Oracle:

- tenant.
- app_user.
- app_user_role.
- app_user_tenant.
- pessoa.
- beneficiario.
- Primary keys.
- Foreign keys.
- Uniques.
- Checks dos enums.
- Índices.
- Campos de auditoria.
- Campos version.

Não usar SQL específico de outro banco.

### 7.2 V2 — dados de demonstração

Tenants:

- unimed-curitiba.
- unimed-florianopolis.
- unimed-joinville.

Usuários:

| Usuário | Senha demonstrativa | Roles | Tenants |
| --- | --- | --- | --- |
| admin | Admin@123 | GLOBAL_ADMIN, TENANT_OPERATOR | Todos |
| osvaldo | Osvaldo@123 | TENANT_OPERATOR | Curitiba e Florianópolis |
| fabricio | Fabricio@123 | TENANT_OPERATOR | Curitiba |
| daniela | Daniela@123 | GLOBAL_ADMIN | Nenhum |

As senhas devem ser armazenadas como hashes BCrypt.

Também criar:

- Ao menos seis Pessoas.
- Beneficiários diferentes nos três tenants.
- Ao menos uma mesma Pessoa vinculada a dois tenants.
- Ao menos uma matrícula igual em tenants diferentes.
- Dados suficientes para paginação e filtros.

## 8. Autenticação e autorização

### 8.1 Dependências

- Spring Security.
- OAuth2 Resource Server/Jose para processar JWT.
- Spring Security Test.

### 8.2 Endpoints públicos

- POST /api/v1/auth/login.
- /actuator/health.
- /v3/api-docs/**.
- /swagger-ui/**.
- /swagger-ui.html.

Todos os demais endpoints exigem JWT.

### 8.3 Login

Requisição:

~~~http
POST /api/v1/auth/login
Content-Type: application/json
~~~

~~~json
{
  "username": "osvaldo",
  "password": "Osvaldo@123"
}
~~~

Resposta:

~~~json
{
  "accessToken": "...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": 2,
    "nome": "Osvaldo",
    "username": "osvaldo",
    "roles": ["TENANT_OPERATOR"],
    "tenants": [
      {
        "id": "unimed-curitiba",
        "nome": "Unimed Curitiba"
      },
      {
        "id": "unimed-florianopolis",
        "nome": "Unimed Florianópolis"
      }
    ]
  }
}
~~~

A lista deve refletir todos os tenants autorizados. No seed, Osvaldo possui dois tenants.

Claims obrigatórias:

- sub.
- ID do usuário.
- username.
- roles.
- IDs dos tenants permitidos.
- iat.
- exp.

Configuração:

- Segredo via JWT_SECRET.
- Expiração via JWT_EXPIRATION, expressa em segundos; o valor demonstrativo é 3600.
- Nunca registrar token ou senha nos logs.

Endpoints auxiliares:

- GET /api/v1/auth/me.
- GET /api/v1/tenants.

GET /api/v1/tenants retorna somente os tenants autorizados ao usuário.

### 8.4 Contexto do tenant

Implementar um filtro executado após a autenticação. Para endpoints de Beneficiário:

1. Ler X-Tenant-ID.
2. Validar presença.
3. Validar formato: entre 1 e 64 caracteres, com o padrão de slug minúsculo <code>^[a-z0-9]+(?:-[a-z0-9]+)*$</code>.
4. Validar se o ID pertence às claims de tenants permitidos.
5. Validar se o tenant existe e está ativo.
6. Inserir o tenant no TenantContext.
7. Executar a cadeia.
8. Limpar o contexto em finally.

Códigos:

| Situação | HTTP | code |
| --- | ---: | --- |
| Header ausente | 400 | TENANT_REQUIRED |
| Header inválido | 400 | INVALID_TENANT |
| Tenant fora das claims do usuário | 403 | TENANT_ACCESS_DENIED |
| Tenant inexistente ou inativo | 403 | TENANT_ACCESS_DENIED |

INVALID_TENANT cobre exclusivamente valores ausentes das regras de formato. Por decisão atual, um ID bem-formado fora das claims, inexistente ou inativo retorna TENANT_ACCESS_DENIED, sem revelar a existência do tenant.

## 9. API de Pessoas

Base: /api/v1/pessoas

Endpoints:

~~~text
POST   /api/v1/pessoas
GET    /api/v1/pessoas
GET    /api/v1/pessoas/{id}
PUT    /api/v1/pessoas/{id}
DELETE /api/v1/pessoas/{id}
~~~

Listagem:

~~~http
GET /api/v1/pessoas?page=0&size=20&nome=vinicius&cpf=123
~~~

Resposta paginada padronizada:

~~~json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
~~~

Semântica HTTP:

- Criação: 201 Created e header Location.
- Atualização: 200 OK.
- Exclusão: 204 No Content.
- Pessoa inexistente: 404.

Atualização exige a versão anteriormente retornada:

~~~json
{
  "nome": "Nome atualizado",
  "cpf": "12345678909",
  "dataNascimento": "1990-01-01",
  "email": "email@exemplo.com",
  "version": 0
}
~~~

Versão desatualizada retorna 409 com code STALE_RESOURCE.

## 10. API de Beneficiários

Base: /api/v1/beneficiarios

Todos os endpoints exigem Authorization Bearer e X-Tenant-ID.

~~~text
POST   /api/v1/beneficiarios
GET    /api/v1/beneficiarios
GET    /api/v1/beneficiarios/{id}
PUT    /api/v1/beneficiarios/{id}
DELETE /api/v1/beneficiarios/{id}
~~~

Filtros:

~~~http
GET /api/v1/beneficiarios?page=0&size=20&nome=joao&status=ATIVO&matricula=ABC
~~~

Nome e status atendem ao requisito do desafio; matrícula é uma conveniência adicional.

DTO de criação:

~~~json
{
  "pessoaId": 1,
  "matricula": "ABC-123",
  "tipo": "TITULAR",
  "status": "ATIVO",
  "dataAdesao": "2026-01-10"
}
~~~

Não aceitar nem expor tenantId no DTO.

DTO de atualização:

~~~json
{
  "pessoaId": 1,
  "matricula": "ABC-123",
  "tipo": "TITULAR",
  "status": "ATIVO",
  "dataAdesao": "2026-01-10",
  "version": 0
}
~~~

O DTO de atualização contém os campos mutáveis e a version anteriormente retornada, nunca tenantId. Versão desatualizada retorna 409 com code STALE_RESOURCE.

Resposta:

~~~json
{
  "id": 10,
  "pessoa": {
    "id": 1,
    "nome": "João da Silva",
    "cpf": "12345678909"
  },
  "matricula": "ABC-123",
  "tipo": "TITULAR",
  "status": "ATIVO",
  "dataAdesao": "2026-01-10",
  "version": 0,
  "createdAt": "...",
  "updatedAt": "..."
}
~~~

A resposta inclui os dados essenciais da Pessoa para evitar chamadas extras.

O repository usado pelo service deve expor somente operações seguras, como:

- findByIdAndTenantId.
- existsByTenantIdAndMatricula.
- findAllByTenantWithFilters.

O service nunca usa leitura genérica sem tenant.

## 11. Tratamento de erros e correlação

Usar ProblemDetail e Content-Type application/problem+json.

Estrutura:

~~~json
{
  "type": "urn:problem:validation-error",
  "title": "Dados inválidos",
  "status": 400,
  "detail": "A requisição contém campos inválidos.",
  "instance": "/api/v1/pessoas",
  "code": "VALIDATION_ERROR",
  "timestamp": "2026-08-13T12:00:00Z",
  "correlationId": "abc-123",
  "fieldErrors": {
    "cpf": "CPF inválido",
    "nome": "Nome é obrigatório"
  }
}
~~~

Mapeamentos:

| Situação | HTTP |
| --- | ---: |
| JSON inválido | 400 |
| Bean Validation | 400 |
| CPF inválido | 400 |
| Tenant ausente | 400 |
| Login inválido | 401 |
| Sem autenticação | 401 |
| Role insuficiente | 403 |
| Tenant não autorizado | 403 |
| Recurso inexistente | 404 |
| Recurso de outro tenant | 404 |
| CPF duplicado | 409 |
| Matrícula duplicada no tenant | 409 |
| Pessoa em uso | 409 |
| Versão concorrente desatualizada | 409 |
| Erro inesperado | 500 sem stack trace |

Criar:

- GlobalExceptionHandler.
- AuthenticationEntryPoint.
- AccessDeniedHandler.
- Exceções de domínio claras.
- Tradução de DataIntegrityViolationException.
- Tradução de ObjectOptimisticLockingFailureException.

CorrelationIdFilter:

- Executar cedo o bastante para também envolver respostas de autenticação e autorização.
- Ler X-Correlation-ID quando enviado.
- Gerar UUID quando ausente.
- Adicionar o valor ao MDC.
- Retornar o header na resposta.
- Incluir o valor no Problem Details.
- Limpar o MDC em finally.

## 12. OpenAPI

Adicionar:

~~~xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.1.0</version>
</dependency>
~~~

Documentar:

- Bearer JWT.
- Header X-Tenant-ID.
- DTOs.
- Paginação.
- Filtros.
- Códigos de resposta.
- Exemplos de erros.
- Descrição clara da arquitetura multitenant.

URLs:

- http://localhost:8080/swagger-ui/index.html
- http://localhost:8080/v3/api-docs

## 13. Testes do backend

### 13.1 Unitários

- Normalização e validação de CPF.
- Normalização de matrícula.
- PessoaService.
- BeneficiarioService.
- Login e JWT.
- TenantContext.
- Regras de autorização.
- Tratamento de versão.

### 13.2 Spring MVC

- Validação dos DTOs.
- Status HTTP.
- Problem Details.
- Segurança dos endpoints.
- Header obrigatório.
- Role obrigatória.

### 13.3 Integração Oracle Testcontainers

Criar perfil Maven integration.

Dependência:

~~~xml
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers-oracle-free</artifactId>
    <version>2.0.5</version>
    <scope>test</scope>
</dependency>
~~~

Usar Oracle Free e executar as migrations reais.

Cenários obrigatórios:

1. Tenant A lista somente registros do Tenant A.
2. Tenant B não lista registros do Tenant A.
3. Tenant B recebe 404 ao consultar ID do Tenant A.
4. Tenant B não atualiza registro do Tenant A.
5. Tenant B não exclui registro do Tenant A.
6. A tentativa de alteração cross-tenant não modifica o registro original.
7. A mesma matrícula pode existir em A e B.
8. Matrícula duplicada em A retorna 409.
9. A mesma Pessoa pode ser Beneficiário em A e B.
10. Pessoa inexistente ao criar Beneficiário retorna 404.
11. CPF duplicado retorna 409.
12. Pessoa referenciada não pode ser excluída.
13. Versão desatualizada retorna 409.
14. Flyway cria o schema do zero.

Comandos:

~~~powershell
Push-Location backend
.\mvnw.cmd test
.\mvnw.cmd verify -Pintegration
Pop-Location
~~~

Testes unitários não dependem do Oracle do Compose. Integrações iniciam seu próprio container.

## 14. Frontend Vue 3

Criar em frontend/ com:

- Vue 3.
- TypeScript.
- Vite.
- Pinia.
- Vue Router.
- Axios.
- Vitest.
- ESLint.
- Prettier.

Estrutura:

~~~text
frontend/src/
├── api
├── assets
├── components
├── layouts
├── router
├── stores
├── types
├── utils
└── views
    ├── LoginView.vue
    ├── PessoasView.vue
    ├── PessoaFormView.vue
    ├── BeneficiariosView.vue
    └── BeneficiarioFormView.vue
~~~

### 14.1 Login e sessão

- Campos username e senha.
- Mensagem clara em login inválido.
- Token em sessionStorage.
- Nunca registrar senha ou token.
- Interceptor Axios adiciona Bearer.
- Resposta 401 limpa a sessão e redireciona ao login.

### 14.2 Tenant ativo

- Carregar tenants do usuário após o login.
- Zero tenants: ocultar seletor e menu de Beneficiários.
- Um tenant: selecionar automaticamente.
- Dois ou mais: exibir seletor no topo.
- Armazenar tenant ativo em sessionStorage.
- Interceptor adiciona X-Tenant-ID nas operações tenant-scoped.
- Troca de tenant limpa os dados da tela de Beneficiários antes de recarregar.
- Não adicionar X-Tenant-ID em endpoints globais, salvo necessidade explícita.

### 14.3 Tela de Pessoas

- Listagem paginada.
- Filtros por nome e CPF.
- Loading, estado vazio e mensagens de erro.
- Botões criar, editar e excluir somente para GLOBAL_ADMIN.
- Confirmação antes de excluir.
- Formulário com validação.
- CPF formatado visualmente e enviado em formato aceito pelo backend.

### 14.4 Tela de Beneficiários

- Sempre exibir o tenant ativo.
- Listagem paginada.
- Filtros por nome, status e matrícula.
- Criar, editar e excluir.
- Busca de Pessoa global por nome ou CPF.
- Exibir nome, CPF, matrícula, tipo, status e data de adesão.
- Confirmação antes de excluir.
- Nunca manter dados visuais do tenant anterior após troca.
- Não possuir campo tenantId no formulário.

### 14.5 Experiência

- Layout responsivo.
- Navegação acessível.
- Estados de loading, erro e vazio.
- Toast ou alerta para sucesso e erro.
- Erros de validação próximos aos campos.
- Consumir detail e fieldErrors do Problem Details.
- Desabilitar submit durante a requisição.
- Evitar requisições duplicadas.

### 14.6 Testes do frontend

- Auth store.
- Tenant store.
- Interceptor X-Tenant-ID.
- Interceptor de 401.
- Formatação de CPF.
- Ao menos um teste de cada formulário.
- Build sem erros.

Comandos:

~~~powershell
cd frontend
npm ci
npm run lint
npm run test:unit
npm run build
~~~

## 15. Docker e execução local

### 15.1 Backend

Criar backend/Dockerfile multi-stage:

- Stage de build Maven.
- Runtime Java 17.
- Execução com usuário não-root.
- Porta 8080.
- Healthcheck em /actuator/health.

### 15.2 Frontend

Criar frontend/Dockerfile e frontend/nginx.conf:

- Build multi-stage com Node.
- npm ci.
- npm run build.
- Artefatos servidos por Nginx.
- Fallback da SPA para index.html.
- Proxy de /api/ para http://backend:8080.
- Proxy de /v3/api-docs e /swagger-ui é opcional.

### 15.3 Compose final

Serviços:

- oracle.
- backend.
- frontend.

Portas:

- Oracle: 1521.
- Backend: 8080.
- Frontend: 8081.

Dependências:

- Backend aguarda Oracle saudável.
- Frontend aguarda backend saudável.
- Flyway e seed executam automaticamente na inicialização.
- Nenhuma etapa manual.

Variáveis:

- DB_URL.
- DB_USERNAME.
- DB_PASSWORD.
- JWT_SECRET.
- JWT_EXPIRATION.

Criar .env.example. O Compose deve possuir defaults demonstrativos e funcionar sem criar .env manualmente.

Comando:

~~~powershell
docker compose up --build
~~~

URLs:

- Frontend: http://localhost:8081
- Backend: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui/index.html
- Health: http://localhost:8080/actuator/health

## 16. Documentação da entrega

README.md deve conter:

- Visão geral.
- Tecnologias.
- Diagrama Mermaid da arquitetura.
- Diagrama do modelo de dados.
- Como subir com um comando.
- URLs.
- Credenciais demonstrativas.
- Como trocar de tenant.
- Endpoints principais.
- Estratégia multitenant.
- Motivo da coluna discriminadora.
- Prós e contras.
- Como vazamento entre tenants é evitado.
- Estratégia de autenticação.
- Tratamento de erros.
- Concorrência otimista.
- Migrations.
- Dados de seed.
- Execução dos testes.
- Decisões específicas do Oracle.
- Assunções de negócio.
- Limitações.
- Melhorias com mais tempo.
- Instruções de reset do ambiente, com aviso claro sobre perda de dados.
- Aviso de que senhas e segredo do Compose são apenas demonstrativos.

Criar ADRs:

~~~text
docs/adr/
├── 001-multitenancy-discriminator-column.md
├── 002-tenant-selection-header-and-jwt.md
└── 003-oracle-flyway-and-schema-management.md
~~~

Criar também:

- docs/DEMO.md.
- docs/requests.http.

docs/DEMO.md deve fornecer um roteiro de cinco minutos:

1. Login com Osvaldo.
2. Mostrar os dois tenants.
3. Mostrar dados diferentes nos tenants.
4. Mostrar a mesma Pessoa em dois tenants.
5. Demonstrar isolamento.
6. Login com Fabrício e um tenant.
7. Login com Daniela e somente cadastro global.
8. Demonstrar CPF inválido.
9. Demonstrar matrícula duplicada.
10. Mostrar Swagger e testes.

## 17. Integração contínua

Criar .github/workflows/ci.yml para executar:

- Testes unitários do backend.
- Testes de integração Oracle em job separado, com timeout explícito.
- Lint do frontend.
- Testes unitários do frontend.
- Build do frontend.
- Validação de docker compose config.

Os testes completos com Oracle permanecem no perfil Maven integration e rodam em job separado para manter visíveis seu custo e seu tempo de inicialização.

## 18. Definition of Done

A entrega só está completa quando:

- docker compose up --build funciona em ambiente limpo.
- Nenhuma etapa manual de banco ou seed é necessária.
- Oracle fica saudável.
- Flyway executa todas as migrations.
- Backend fica saudável.
- Frontend abre.
- Login funciona.
- Osvaldo possui dois tenants.
- Fabrício possui um tenant.
- Daniela não possui tenant.
- Pessoa é global.
- Beneficiário é isolado por tenant.
- Tenant A não lista dados de B.
- Tenant A não consulta ID de B.
- Tenant A não altera B.
- Tenant A não exclui B.
- CPF inválido retorna erro claro.
- CPF duplicado retorna 409.
- Matrícula duplicada no mesmo tenant retorna 409.
- Matrícula igual em tenants diferentes funciona.
- Pessoa inexistente é rejeitada.
- Pessoa referenciada não é removida.
- Paginação funciona.
- Filtro por nome funciona.
- Filtro por status funciona.
- Problem Details está padronizado.
- Swagger está disponível.
- Testes unitários passam.
- Testes de integração passam.
- Frontend lint, testes e build passam.
- README explica decisões e trade-offs.
- Não há senha real, token, .env ou segredo sensível versionado.
- Não há TODO, código morto ou endpoint incompleto.

## 19. Critérios de fidelidade

- Esta especificação deve ser consultada antes de toda fase de implementação.
- O plano de execução pode decompor e ordenar o trabalho, mas não reduzir requisitos.
- Uma decisão diferente desta especificação exige instrução explícita do usuário e atualização documental.
- Segurança e isolamento devem ser comprovados no banco e em testes, não apenas na interface.
