# Plano de implementação — Desafio Full-Stack Multitenant

## 1. Propósito

Este documento transforma docs/IMPLEMENTATION_SPEC.md em fases executáveis. Ele não autoriza reduzir ou substituir requisitos da especificação. Cada fase deve preservar os invariantes de segurança e terminar com validação proporcional ao risco.

Convenção de caminhos atual: o projeto é um monorepo com o backend em backend/. Salvo quando houver o prefixo explícito da raiz, caminhos de backend como pom.xml, src/, .mvn/ e Dockerfile são relativos a backend/. compose.yaml, AGENTS.md e docs/ permanecem na raiz; frontend/ e db/ serão criados em suas fases próprias.

Status desta fase: somente análise e documentação. Nenhum código de produção, migration, frontend ou arquivo Docker foi criado ou alterado.

## 2. Baseline inspecionado em 17/08/2026, antes da reorganização em monorepo

### 2.1 Estrutura existente

- pom.xml com Spring Boot 4.1.0 e java.version 17.
- Maven Wrapper 3.9.16.
- compose.yaml com apenas Oracle Free gvenzl/oracle-free:23.26.2-slim.
- Oracle do Compose em execução e saudável na porta 1521.
- application.yml com datasource Oracle, Flyway habilitado, ddl-auto: validate, open-in-view: false e Actuator health/info.
- application.properties repetindo spring.application.name.
- Uma única classe de produção: MultitenantApiApplication.
- Um único teste: MultitenantApiApplicationTests com contextLoads.
- Diretórios db/migration, static e templates vazios.
- Sem controllers, DTOs, services, repositories, entidades, segurança, migrations ou tratamento de erros.
- Sem frontend, Dockerfiles, Nginx, README, ADRs, CI ou requests.http.

### 2.2 Dependências presentes

- Actuator.
- Spring Data JPA.
- Flyway e suporte Flyway para Oracle.
- Bean Validation.
- Spring Web MVC.
- Oracle JDBC ojdbc11.
- Lombok.
- Starters modulares de teste de Actuator, JPA, Flyway, Validation e Web MVC.

### 2.3 Dependências e configurações faltantes

- Spring Security.
- OAuth2 Resource Server/Jose.
- Spring Security Test.
- springdoc-openapi-starter-webmvc-ui 3.1.0.
- testcontainers-oracle-free 2.0.5.
- Integração Testcontainers com JUnit Jupiter, se necessária pela abordagem adotada.
- Maven Failsafe e perfil integration.
- JWT_SECRET e JWT_EXPIRATION.
- Jackson configurado para rejeitar propriedades desconhecidas.
- Configuração de testes unitários independente do Oracle do Compose.
- Serviços backend e frontend no Compose.
- Cobertura de .env e artefatos frontend no .gitignore.

### 2.4 Inconsistências encontradas

| Item | Estado observado | Impacto | Tratamento previsto |
| --- | --- | --- | --- |
| Package base | Código em br.com.desafio.multitenantapi; especificação exige br.com.desafio.multitenant | Novos packages irmãos não seriam encontrados pelo component scan | Realocar classe principal e teste atomicamente na Fase 1 |
| Java local | Terminal usa OpenJDK 8.0.292 | Spring Boot 4.1.0 e release 17 não podem ser validados | Configurar JDK 17 antes dos builds |
| Node local | Node 16.20.0 e npm 8.19.4 | Pode ser incompatível com Vite moderno | Fixar Node LTS compatível no Docker/CI e documentar requisito local |
| Config Spring | application.yml e application.properties coexistem | Duplicidade e risco de precedência inesperada | Consolidar em YAML na Fase 1 |
| Smoke test | @SpringBootTest usa datasource real padrão | Unit tests passam a depender do Compose | Isolar configuração de testes e reservar Oracle a Testcontainers |
| Flyway | Local configurado, porém sem migrations | Startup com schema vazio não atende ao validate | Implementar V1 e V2 antes de validar contexto completo |
| Compose | Somente Oracle | Não entrega o full stack | Expandir na Fase 8 |
| Git | Não havia .git na pasta nem em ancestrais no início da análise | add/commit não funcionam sem inicialização | Inicializar somente para atender ao commit solicitado e registrar o fato |
| Ignore | Não cobre .env e saídas frontend | Risco de versionar segredo/artefatos | Ampliar na fase de infraestrutura |

### 2.5 Validações já realizadas

- Inventário integral dos arquivos e diretórios.
- Leitura de pom.xml, compose.yaml, configurações, fontes, teste e metadados relevantes.
- docker compose config executado com sucesso.
- docker compose ps confirmou Oracle saudável.
- java -version confirmou Java 8 ativo.
- Maven Wrapper confirmou Maven 3.9.16 executando sobre Java 8.

Os testes Maven não foram executados nesta fase porque o JDK ativo é incompatível. Nenhum teste funcional existe ainda além do contextLoads dependente da configuração real.

## 3. Sequência de implementação

### Fase 0 — orientação e especificação

Objetivo: congelar regras, registrar o baseline e orientar todas as fases seguintes.

Arquivos:

- AGENTS.md.
- docs/IMPLEMENTATION_SPEC.md.
- docs/IMPLEMENTATION_PLAN.md.

Critérios de aceitação:

- Especificação integral documentada.
- Invariantes tenant-safe destacados.
- Estado atual e lacunas registrados.
- Fases, arquivos previstos, riscos e comandos de validação definidos.
- Nenhum arquivo de produção alterado.

### Fase 1 — toolchain, dependências e fundação do backend

Objetivo: deixar o esqueleto coerente e compilável com Java 17, sem criar regras de negócio incompletas.

Arquivos previstos:

- pom.xml.
- src/main/resources/application.yml.
- Remoção consolidada de src/main/resources/application.properties.
- .gitignore.
- src/main/java/br/com/desafio/multitenant/MultitenantApiApplication.java.
- src/test/java/br/com/desafio/multitenant/MultitenantApiApplicationTests.java.
- src/test/resources/application-test.yml ou configuração equivalente.

Trabalho:

- Adicionar Security, Resource Server/Jose, spring-security-test, springdoc e Testcontainers.
- Configurar Surefire/Failsafe e perfil integration.
- Realocar a classe principal e seu teste para o package fechado.
- Configurar JWT e Jackson por propriedades.
- Proteger desde já .env, frontend/node_modules, frontend/dist e demais artefatos previstos antes de executar ferramentas Node.
- Ativar explicitamente o perfil de teste com @ActiveProfiles("test") ou mecanismo equivalente, ou substituir o contextLoads por teste focado.
- Definir estratégia de teste para que unitários e MVC não usem o Oracle do Compose nem substituam as integrações Oracle por H2.
- Avaliar e remover Lombok caso permaneça sem uso; nunca usar @Data em entidades.
- Confirmar por dependency tree a presença das classes JOSE/JWT necessárias.

Critérios de aceitação:

- O package base é único e correto.
- O build reconhece Java 17.
- O teste padrão não depende do Oracle do Compose.
- Dependências resolvem sem conflito.
- Nenhuma funcionalidade fictícia é adicionada.

Validação:

~~~powershell
java -version
Push-Location backend
.\mvnw.cmd dependency:tree
.\mvnw.cmd test
Pop-Location
~~~

### Fase 2 — schema Oracle, seed e domínio persistente

Objetivo: criar o modelo completo por Flyway e mapear entidades com validação de schema.

Arquivos previstos:

- src/main/resources/db/migration/V1__create_schema.sql.
- src/main/resources/db/migration/V2__seed_demo_data.sql.
- src/main/java/br/com/desafio/multitenant/shared/audit/AuditableEntity.java.
- src/main/java/br/com/desafio/multitenant/tenant/domain/Tenant.java.
- src/main/java/br/com/desafio/multitenant/auth/domain/AppUser.java.
- src/main/java/br/com/desafio/multitenant/auth/domain/UserRole.java.
- src/main/java/br/com/desafio/multitenant/pessoa/domain/Pessoa.java.
- src/main/java/br/com/desafio/multitenant/beneficiario/domain/Beneficiario.java.
- Enums de role, tipo e status nos respectivos módulos.
- Repositories de infraestrutura estritamente necessários.
- Testes de migration e mapeamento no perfil integration.

Trabalho:

- Criar tabelas, PKs, FKs, uniques, checks e índices em SQL Oracle.
- Escolher geração de IDs compatível com Oracle e JPA.
- Mapear auditoria, timestamps e @Version.
- Criar hashes BCrypt válidos no seed.
- Garantir os quatro usuários, três tenants e cenários demonstrativos.
- Manter Pessoa sem tenant e Beneficiário com tenant obrigatório.
- Não adicionar unique em pessoa_id + tenant_id.

Critérios de aceitação:

- Flyway cria um schema vazio do zero.
- Hibernate valida o schema sem modificá-lo.
- Constraints refletem todas as invariantes persistentes.
- Seeds permitem paginação, filtros e demonstração cross-tenant segura.
- Senhas seed não ficam em texto puro no banco.

Validação:

~~~powershell
Push-Location backend
.\mvnw.cmd verify -Pintegration
Pop-Location
docker compose config --quiet
~~~

### Fase 3 — segurança, JWT, tenant context, correlação e erros

Objetivo: estabelecer as barreiras transversais antes dos CRUDs.

Arquivos previstos:

- auth/api/AuthController.java e DTOs de login/resposta.
- auth/application/AuthenticationService.java.
- auth/infrastructure/SecurityConfig.java.
- auth/infrastructure/JwtService.java ou componentes de encoder/decoder equivalentes.
- auth/infrastructure/ProblemAuthenticationEntryPoint.java.
- auth/infrastructure/ProblemAccessDeniedHandler.java.
- tenant/api/TenantController.java.
- tenant/application/TenantService.java.
- tenant/infrastructure/TenantRepository.java.
- tenant/infrastructure/TenantContext.java.
- tenant/infrastructure/TenantContextFilter.java.
- shared/error/GlobalExceptionHandler.java.
- shared/error/DomainException e exceções específicas.
- shared/web/CorrelationIdFilter.java.
- shared/config/JacksonConfig.java, caso propriedades não bastem.
- Testes unitários e MVC correspondentes.

Trabalho:

- Autenticar usuário e senha com BCrypt.
- Emitir JWT com as claims obrigatórias.
- Manter públicos somente login, health, OpenAPI e Swagger; todos os demais endpoints exigem JWT.
- Autorizar Pessoas com leitura para qualquer autenticado e escrita somente para GLOBAL_ADMIN.
- Autorizar Beneficiários somente para TENANT_OPERATOR com acesso ao tenant selecionado e ativo.
- Implementar /auth/me e /tenants.
- Validar presença, formato, autorização e atividade de X-Tenant-ID.
- Aplicar TenantContextFilter somente a /api/v1/beneficiarios/**, após a autenticação.
- Limpar TenantContext e MDC em finally.
- Executar CorrelationIdFilter cedo o bastante para também cobrir erros 401 e 403.
- Padronizar Problem Details e traduções 400/401/403/404/409/500.
- Não registrar senha ou token.

Critérios de aceitação:

- Endpoints públicos e protegidos seguem a matriz definida.
- Tenant do header nunca amplia permissões do JWT.
- Usuário sem tenant não ganha acesso a Beneficiários.
- Erros de Security também usam application/problem+json.
- X-Correlation-ID é propagado ou gerado em todas as respostas.

Validação:

~~~powershell
Push-Location backend
.\mvnw.cmd test
.\mvnw.cmd verify -Pintegration
Pop-Location
~~~

### Fase 4 — API global de Pessoas

Objetivo: entregar o CRUD e a busca global de Pessoas com autorização e concorrência.

Arquivos previstos:

- pessoa/api/PessoaController.java.
- pessoa/api/PessoaCreateRequest.java.
- pessoa/api/PessoaUpdateRequest.java.
- pessoa/api/PessoaResponse.java.
- pessoa/application/PessoaService.java.
- pessoa/domain/Cpf.java ou utilitário de domínio equivalente.
- pessoa/infrastructure/PessoaRepository.java.
- shared/pagination/PageResponse.java.
- Testes de CPF, service, controller e integração.

Trabalho:

- Normalizar e validar CPF formatado ou não.
- Validar nome, data de nascimento e email.
- Implementar paginação e filtros nome/CPF.
- Restringir escrita a GLOBAL_ADMIN e permitir leitura autenticada.
- Criar com Location, atualizar com version e excluir com 204.
- Traduzir CPF duplicado, Pessoa em uso e versão obsoleta para 409.

Critérios de aceitação:

- Pessoa nunca possui tenantId.
- Limite de página 100 é aplicado e validado.
- Entidade JPA não aparece no contrato HTTP.
- Exclusão referenciada falha sem remover dados.
- Update perdido é impedido por @Version.

### Fase 5 — API tenant-scoped de Beneficiários

Objetivo: entregar o CRUD e os filtros de Beneficiários com isolamento comprovado.

Arquivos previstos:

- beneficiario/api/BeneficiarioController.java.
- beneficiario/api/BeneficiarioCreateRequest.java.
- beneficiario/api/BeneficiarioUpdateRequest.java.
- beneficiario/api/BeneficiarioResponse.java.
- beneficiario/api/BeneficiarioPessoaResponse.java.
- beneficiario/application/BeneficiarioService.java.
- beneficiario/domain/Matricula.java ou normalizador equivalente.
- beneficiario/infrastructure/BeneficiarioRepository.java.
- Specifications/queries explicitamente tenant-scoped, se necessárias.
- Testes unitários, MVC e integração cross-tenant.

Trabalho:

- Obter tenant somente do TenantContext.
- Nunca aceitar ou expor tenantId nos DTOs.
- Normalizar matrícula com trim e uppercase.
- Validar Pessoa global existente.
- Implementar filtros nome, status e matrícula.
- Buscar, atualizar e excluir sempre por id + tenantId.
- Exigir version no BeneficiarioUpdateRequest e traduzir versão obsoleta para 409 STALE_RESOURCE.
- Retornar 404 para IDs de outro tenant.
- Traduzir matrícula duplicada no mesmo tenant para 409.
- Incluir resumo de Pessoa na resposta.

Critérios de aceitação:

- Nenhum repository genérico inseguro é usado pelo service.
- A e B podem ter a mesma matrícula.
- A mesma Pessoa pode estar em A e B.
- Operações cross-tenant não revelam nem modificam registros.
- Todas as consultas são paginadas e iniciam pelo tenant.
- Atualizações concorrentes com version desatualizada retornam 409 sem sobrescrever o registro.

### Fase 6 — OpenAPI e consolidação dos testes backend

Objetivo: documentar o contrato e fechar a matriz de testes obrigatórios.

Arquivos previstos:

- shared/config/OpenApiConfig.java.
- Anotações e exemplos nos controllers/DTOs ou customizers centralizados.
- Suites unitárias e MVC por módulo.
- Suites de integração com sufixo IT.
- Infraestrutura Testcontainers compartilhada somente entre integrações.

Trabalho:

- Documentar Bearer, X-Tenant-ID, filtros, paginação e Problem Details.
- Cobrir integralmente os cenários da Seção 13 da especificação.
- Assegurar que migrations reais rodam no container de teste.
- Evitar estado compartilhado e dependência de ordem entre testes.

Critérios de aceitação:

- /v3/api-docs e Swagger UI carregam.
- Unitários passam sem Compose.
- verify -Pintegration inicia Oracle próprio e passa.
- Testes provam não leitura, não atualização e não exclusão cross-tenant.

### Fase 7 — frontend Vue

Objetivo: criar a interface completa, responsiva e alinhada à autorização do backend.

Arquivos previstos:

- frontend/package.json e package-lock.json.
- frontend/.gitignore, se a proteção equivalente não estiver centralizada na raiz.
- frontend/tsconfig*.json, vite.config.ts, vitest config, ESLint e Prettier.
- frontend/index.html.
- frontend/src/main.ts e App.vue.
- frontend/src/api/client.ts e módulos de API.
- frontend/src/router/index.ts.
- frontend/src/stores/auth.ts e tenant.ts.
- frontend/src/types para contratos e Problem Details.
- frontend/src/utils/cpf.ts.
- frontend/src/layouts/AppLayout.vue.
- frontend/src/components para paginação, seletor de tenant, alertas e formulários.
- As cinco views definidas na especificação.
- Testes de stores, interceptors, CPF e formulários.

Trabalho:

- Armazenar token e tenant ativo em sessionStorage.
- Adicionar Bearer a chamadas autenticadas.
- Adicionar X-Tenant-ID apenas a chamadas tenant-scoped.
- Tratar 401 limpando sessão.
- Aplicar regras de zero, um ou vários tenants.
- Invalidar estado e respostas pendentes ao trocar tenant.
- Consumir detail e fieldErrors.
- Implementar estados loading, vazio, sucesso e erro.
- Esconder ações globais sem GLOBAL_ADMIN, mantendo o backend como autoridade.

Critérios de aceitação:

- Nenhum formulário de Beneficiário contém tenantId.
- Dados do tenant anterior somem imediatamente na troca.
- Submits duplicados são impedidos.
- Navegação, formulários e mensagens são acessíveis.
- Lint, testes e build passam.

Validação:

~~~powershell
cd frontend
npm ci
npm run lint
npm run test:unit
npm run build
~~~

### Fase 8 — imagens, Nginx e Compose full stack

Objetivo: permitir execução integral com um único comando.

Arquivos previstos:

- backend/Dockerfile.
- backend/.dockerignore.
- frontend/Dockerfile.
- frontend/nginx.conf.
- compose.yaml.
- .env.example.
- Revisão final de .gitignore e .dockerignore.

Trabalho:

- Criar build multi-stage do backend e runtime Java 17 não-root.
- Criar build multi-stage do frontend e runtime Nginx.
- Configurar fallback SPA e proxy /api.
- Acrescentar backend e frontend ao Compose.
- Usar healthchecks e depends_on com condições de saúde.
- Fornecer defaults exclusivamente demonstrativos.
- Manter persistência Oracle existente.

Critérios de aceitação:

- docker compose up --build inicia os três serviços sem etapa manual.
- Flyway e seed executam automaticamente.
- Frontend, backend, Swagger e health respondem nas portas definidas.
- Containers respeitam dependências de saúde.
- Nenhum segredo real é versionado.

### Fase 9 — documentação final e CI

Objetivo: preparar avaliação, demonstração e automação de qualidade.

Arquivos previstos:

- README.md.
- docs/adr/001-multitenancy-discriminator-column.md.
- docs/adr/002-tenant-selection-header-and-jwt.md.
- docs/adr/003-oracle-and-flyway.md.
- docs/DEMO.md.
- requests.http.
- .github/workflows/ci.yml.

Trabalho:

- Documentar arquitetura, modelo, decisões, execução, testes e limitações.
- Criar roteiro demonstrativo de cinco minutos.
- Incluir requisições reproduzíveis.
- Configurar CI para backend unitário e qualidade/build frontend.
- Documentar integração Oracle fora do caminho rápido da CI.

Critérios de aceitação:

- README contém todos os tópicos obrigatórios.
- Diagramas Mermaid renderizam.
- Credenciais são explicitamente demonstrativas.
- CI usa Java e Node compatíveis e executa todos os jobs rápidos.

### Fase 10 — validação end-to-end

Objetivo: comprovar a Definition of Done em ambiente limpo.

Ordem:

1. Confirmar JDK, Docker e Node suportados.
2. Executar testes unitários backend.
3. Executar integrações Oracle.
4. Executar lint, testes e build frontend.
5. Validar o Compose.
6. Subir o stack completo.
7. Executar smoke tests e roteiro de demonstração.
8. Auditar logs, segredos, TODOs, contratos e isolamento.

Critérios:

- Todos os itens da Definition of Done em docs/IMPLEMENTATION_SPEC.md marcados e comprovados.
- Falhas conhecidas documentadas; nenhuma falha de segurança aceita.
- git diff --check limpo e status revisado antes do commit final.

## 4. Estratégia de testes

| Camada | Ferramenta | Escopo | Dependência externa |
| --- | --- | --- | --- |
| Domínio/service | JUnit e Mockito | Normalizadores, validações, autorização, versionamento | Nenhuma |
| MVC slice | Spring MVC e Security Test | Contratos, DTOs, status, Problem Details, headers e roles | Nenhuma |
| Persistência/integração | Testcontainers Oracle Free | SQL real, Flyway, constraints e isolamento | Container próprio |
| Frontend unitário | Vitest | Stores, interceptors, utilitários e formulários | API simulada |
| End-to-end manual | Docker Compose e requests.http | Fluxo completo demonstrativo | Stack local |

Regras de teste:

- Testes unitários nunca assumem o Oracle do Compose.
- Integrações devem iniciar de schema vazio.
- Testes cross-tenant verificam também que o registro original não mudou.
- Conflitos de banco devem ser testados por constraint, não apenas por exists prévio.
- Paginação usa ordenação determinística.
- Segurança deve ser exercitada tanto sem autenticação quanto com role/tenant insuficiente.

## 5. Riscos e mitigação

| Risco | Severidade | Mitigação |
| --- | --- | --- |
| Vazamento cross-tenant por query genérica | Crítica | APIs de repository tenant-safe, revisão de SQL/JPQL e testes negativos |
| Confiar no X-Tenant-ID sem JWT | Crítica | Validar header contra claims e tenant ativo antes do contexto |
| Package principal fora da árvore dos módulos | Alta | Realocação atômica na Fase 1 e teste de contexto |
| Java 8 ativo | Alta | Exigir JDK 17 antes de qualquer build Maven |
| Node local antigo | Média | Fixar Node LTS compatível em Docker/CI e documentar preflight |
| Springdoc 3.1.0 incompatível com a versão exata do Boot | Média | Validar build e endpoints cedo, mantendo a versão fechada pelo usuário |
| Coordenadas/API do Testcontainers 2.0.5 | Média | Resolver dependency tree e executar um teste mínimo de container antes da suíte |
| Particularidades Oracle em DDL, IDs e índices | Alta | Usar SQL Oracle e validar V1 em banco vazio real |
| Corrida entre exists e insert | Alta | Constraint composta no banco e tradução de DataIntegrityViolationException |
| Lost update | Alta | @Version, versão no DTO e teste com versão obsoleta |
| contextLoads depender do Compose | Média | Perfil de teste isolado ou substituição por testes focados |
| Estado visual antigo após troca de tenant | Alta | Limpar store antes da recarga e ignorar/cancelar respostas antigas |
| Token ou senha em logs/commits | Crítica | Interdição explícita, revisão de logs, .gitignore e secrets de CI |
| Healthcheck indisponível em imagem runtime | Média | Escolher mecanismo presente na imagem e testar no Compose |
| Inicialização Git incluir baseline inteiro | Baixa | Revisar status e registrar que o primeiro commit captura o esqueleto existente |
| OneDrive e caminhos com caracteres especiais | Média | Usar Maven/Node/Docker em caminhos literais e validar scripts no Windows |

## 6. Comandos de validação

### Preflight

~~~powershell
java -version
Push-Location backend
.\mvnw.cmd --version
Pop-Location
node --version
npm --version
docker version
docker compose version
docker compose config --quiet
docker compose ps
~~~

### Backend

~~~powershell
Push-Location backend
.\mvnw.cmd test
.\mvnw.cmd verify -Pintegration
Pop-Location
~~~

### Frontend

~~~powershell
cd frontend
npm ci
npm run lint
npm run test:unit
npm run build
~~~

### Full stack

~~~powershell
docker compose config --quiet
docker compose up --build
docker compose ps
docker compose logs --tail 200 backend
docker compose logs --tail 200 frontend
~~~

docker compose down pode ser usado para encerrar containers preservando volumes. O agente nunca deve executar docker compose down -v. Um reset destrutivo, se documentado para uso humano, deve conter aviso explícito de perda de dados.

### Qualidade e Git

~~~powershell
rg -n "TODO|FIXME|HACK" .
git diff --check
git status --short
~~~

## 7. Gate de revisão por fase

Antes de concluir cada fase:

1. Releia os invariantes relevantes em docs/IMPLEMENTATION_SPEC.md.
2. Confirme que somente arquivos da fase foram alterados.
3. Execute os testes aplicáveis.
4. Verifique que nenhuma query de Beneficiário perdeu tenantId.
5. Revise Problem Details e ausência de stack trace.
6. Revise logs e arquivos versionados em busca de segredos.
7. Atualize documentação apenas quando a implementação real mudar.
8. Relate comandos executados, resultados e limitações do ambiente.

## 8. Dúvidas bloqueantes atuais

Não há dúvida funcional bloqueante: as decisões de arquitetura, domínio, segurança, API, frontend e entrega estão fechadas na especificação.

Há dois bloqueios de ambiente para fases futuras:

- O terminal precisa apontar para JDK 17 antes de validar o backend.
- O Node local precisa ser atualizado para uma versão LTS compatível antes de validar o frontend fora do Docker.

No início desta fase não havia repositório Git. Git e identidade global estavam configurados na máquina; como o Prompt 0 exige explicitamente git add e git commit, falta inicializar o repositório local. Isso não altera código de produção, mas fará o primeiro commit capturar também o esqueleto existente e deve ser registrado no relatório final.
