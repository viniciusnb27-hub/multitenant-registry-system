# Orientações para agentes

## Escopo e fonte de verdade

Estas instruções valem para todo o repositório.

Antes de planejar ou alterar qualquer implementação:

1. Leia integralmente docs/IMPLEMENTATION_SPEC.md.
2. Leia docs/IMPLEMENTATION_PLAN.md e identifique a fase em execução.
3. Inspecione o estado atual dos arquivos e do Git.
4. Preserve alterações existentes que não pertençam à tarefa.

docs/IMPLEMENTATION_SPEC.md é a fonte de verdade funcional e arquitetural. Se houver conflito entre o plano e a especificação, prevalece a especificação. Uma instrução explícita mais recente do usuário prevalece sobre ambos.

## Stack fechada

- Monorepo organizado em backend/ e frontend/; as migrations ficam no backend e a infraestrutura Oracle no compose.yaml da raiz.
- Backend em backend/, com Java 17, Spring Boot 4.1.0 e Maven Wrapper.
- Banco Oracle Database Free.
- Schema criado e evoluído exclusivamente pelo Flyway.
- Hibernate configurado com ddl-auto: validate.
- Frontend em frontend/, com Vue 3, TypeScript, Vite, Pinia, Vue Router e Axios.
- Testes com JUnit, Mockito, Spring MVC, Vitest e Testcontainers com Oracle Free.
- Entrega local por docker compose up --build.

Não trocar versões de Java ou Spring Boot, não substituir o Oracle e não introduzir criação de schema pelo Hibernate.

## Invariantes não negociáveis

- Pessoa é global e nunca possui tenantId.
- Beneficiario pertence a exatamente um tenant.
- DTOs de criação e atualização de Beneficiário não recebem nem expõem tenantId.
- O tenant de uma operação vem somente do contexto validado da requisição.
- X-Tenant-ID seleciona um tenant; as claims do JWT autorizam esse tenant.
- Todo acesso a Beneficiário por ID usa id + tenantId.
- Toda listagem, atualização e exclusão de Beneficiário aplica tenantId na consulta ao banco.
- É proibido usar findAll() ou findById() sem escopo de tenant no fluxo de Beneficiário.
- Recurso pertencente a outro tenant deve parecer inexistente e retornar 404.
- Tenant não autorizado retorna 403; header obrigatório ausente retorna 400.
- O frontend não é autoridade de segurança.
- Entidades JPA nunca são retornadas diretamente por controllers.
- Toda entidade atualizável usa @Version e versão informada pelo cliente.
- Toda listagem é paginada, com tamanho máximo 100.
- Erros de persistência são traduzidos e nunca expõem stack trace ao cliente.

Qualquer alteração que enfraqueça essas regras deve ser interrompida e revista.

## Organização e padrões de código

- Package base final: br.com.desafio.multitenant.
- Módulos: shared, auth, tenant, pessoa e beneficiario.
- Dentro dos módulos, separar api, application, domain e infrastructure quando aplicável.
- Controllers dependem de services, nunca diretamente de repositories.
- Services definem os limites transacionais.
- Consultas usam @Transactional(readOnly = true).
- Usar injeção por construtor.
- Records podem ser usados para DTOs.
- Fazer mapeamento manual; não adicionar biblioteca de mapeamento sem necessidade demonstrada.
- Não usar @Data em entidades JPA.
- Evitar relacionamentos bidirecionais.
- Não criar abstrações genéricas de CRUD.
- Não deixar TODO, métodos vazios, mocks de produção ou implementações fictícias.
- Configurar Jackson para rejeitar propriedades desconhecidas.

O esqueleto inicial usa br.com.desafio.multitenantapi. A realocação para o package fechado deve ocorrer de forma atômica em uma fase de implementação, incluindo a classe principal e seu teste, para manter o component scan correto.

## Persistência e Oracle

- Migrations ficam em backend/src/main/resources/db/migration e continuam sendo a fonte única do schema.
- V1__create_schema.sql cria tabelas, chaves, constraints, checks, índices, auditoria e versões.
- V2__seed_demo_data.sql cria os tenants, usuários e dados demonstrativos definidos na especificação.
- Usar apenas sintaxe compatível com Oracle.
- CPF é persistido somente com 11 dígitos e possui unicidade global.
- Matrícula é persistida com trim e uppercase e possui unicidade por tenant.
- Não adicionar unicidade em (pessoa_id, tenant_id).
- As consultas de Beneficiário devem começar logicamente pelo filtro de tenant.

## Segurança, contexto e erros

- Nunca registrar senha, hash sensível ou token.
- JWT deve conter usuário, roles e IDs dos tenants autorizados.
- Qualquer usuário autenticado pode consultar Pessoas; somente GLOBAL_ADMIN pode criar, alterar ou excluir Pessoas.
- Somente TENANT_OPERATOR com acesso ao tenant selecionado e ativo pode operar Beneficiários.
- TenantContextFilter se aplica somente a /api/v1/beneficiarios/** e deve executar após a autenticação.
- Somente login, health, OpenAPI e Swagger são públicos; todos os demais endpoints exigem JWT.
- O TenantContext deve ser preenchido após autenticação e sempre limpo em finally.
- O tenant selecionado deve existir, estar ativo e constar no JWT.
- Respeitar os códigos TENANT_REQUIRED, INVALID_TENANT e TENANT_ACCESS_DENIED definidos na especificação.
- CorrelationIdFilter deve propagar ou gerar X-Correlation-ID, usar MDC e limpar o contexto em finally.
- Respostas de erro usam ProblemDetail e application/problem+json, com code, timestamp, correlationId e fieldErrors quando aplicável.
- Autenticação e autorização devem possuir handlers próprios para 401 e 403.

## Testes obrigatórios

- Unitários não podem depender do Oracle iniciado pelo Compose.
- Integrações Oracle usam Testcontainers e migrations reais.
- Toda correção de isolamento deve incluir teste que falhe sem o escopo de tenant.
- Cobrir sucesso, validação, autorização, conflito e concorrência otimista.
- O frontend deve cobrir stores, interceptors, CPF e ao menos um teste por formulário.

Comandos de validação no Windows:

~~~powershell
java -version
Push-Location backend
.\mvnw.cmd test
.\mvnw.cmd verify -Pintegration
Pop-Location
docker compose config --quiet
docker compose up --build
docker compose ps
Push-Location frontend
npm ci
npm run lint
npm run test:unit
npm run build
Pop-Location
~~~

Use somente os comandos aplicáveis à fase. Confirme Java 17 antes de executar Maven; o ambiente observado na criação deste arquivo estava apontando para Java 8.

## Docker, Git e segurança operacional

- Não executar docker compose down -v.
- Não remover volumes, dados ou arquivos sem autorização explícita.
- Não alterar Java, Spring Boot ou o banco definidos.
- Não versionar .env, senhas reais, tokens ou segredos.
- Valores padrão do Compose devem ser apenas demonstrativos e identificados como tais.
- Antes de git add, inspecionar git status e não incluir alterações alheias.
- Não usar operações destrutivas como git reset --hard ou git checkout --.
- Ao final de cada fase, executar validações proporcionais ao risco e relatar comandos não executados.

## Estado inicial relevante

Na análise de 17/08/2026:

- Oracle estava saudável no Compose.
- O projeto continha apenas a aplicação Spring mínima e um contextLoads.
- Não havia migrations, frontend, segurança, APIs, README ou CI.
- O Java ativo do terminal era 8, incompatível com o Java 17 do POM.
- application.yml e application.properties duplicavam spring.application.name.
- A pasta não possuía metadados Git; qualquer inicialização deve ser relatada claramente.
