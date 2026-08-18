# ADR 003 — Oracle, Flyway e gestão do schema

## Status

Aceito em 18 de agosto de 2026.

## Contexto

Durante a apresentação do desafio, o time informou que Oracle é o banco utilizado no ambiente-alvo, embora o exercício permitisse escolher outro banco relacional. Por isso, Oracle foi escolhido para reduzir a distância entre a solução demonstrada e o contexto tecnológico real da vaga.

Essa escolha é independente da estratégia multitenant: o modelo shared database/shared schema com coluna discriminadora não depende especificamente de Oracle.

Gerar tabelas automaticamente pelo ORM dificultaria revisar e reproduzir o schema. Executar scripts manualmente também contrariaria o requisito de uma única inicialização pelo Compose.

## Decisão

- Usar Oracle Database Free na imagem `gvenzl/oracle-free:23.26.2-slim`.
- Persistir seus dados no volume nomeado `oracle-data`.
- Versionar o schema exclusivamente com Flyway.
- Manter `V1__create_schema.sql` para tabelas, sequências, chaves, checks e índices.
- Manter `V2__seed_demo_data.sql` para os dados demonstrativos.
- Executar Flyway automaticamente na inicialização do Spring Boot, depois que o healthcheck do Oracle estiver verde.
- Configurar Hibernate com `ddl-auto=validate` e `open-in-view=false`.
- Executar integrações com Oracle Free via Testcontainers e as mesmas migrations da aplicação.

O Compose não executa SQL manual e não possui um serviço de migration separado. Em um banco vazio, o backend aplica V1 e V2 e só então o Hibernate valida os mapeamentos. Em reinicializações, o histórico do Flyway impede reaplicações indevidas.

## Alternativas consideradas

### Geração de schema pelo Hibernate

Rejeitada porque `create`, `update` e `create-drop` tornam mudanças menos explícitas, não fornecem um histórico operacional adequado e podem divergir entre ambientes.

### Scripts SQL manuais no Compose

Rejeitados porque adicionariam ordem e passos de instalação paralelos ao ciclo normal da aplicação. O artefato implantado deve ser responsável por verificar sua versão de schema.

### Liquibase

Atenderia ao versionamento, mas Flyway oferece o fluxo SQL direto suficiente para o escopo e já integra com a inicialização do Spring Boot.

### Outro banco relacional

PostgreSQL ou outro SGBD poderia implementar o mesmo modelo, mas não exercitaria as decisões específicas de Oracle que desejamos demonstrar. H2 foi descartado para integração porque não reproduz fielmente a semântica Oracle.

## Consequências positivas

- Schema auditável, versionado e recriável do zero.
- Mesmo DDL no ambiente da aplicação e nos testes de integração.
- Constraints do banco continuam sendo a garantia final contra corridas.
- Hibernate detecta divergências sem alterar o schema.
- Seed disponível automaticamente no fluxo `docker compose up --build`.

## Consequências negativas

- O container Oracle consome mais recursos e inicia mais lentamente que bancos leves.
- A sintaxe das migrations possui particularidades Oracle e reduz portabilidade imediata.
- Testes Testcontainers completos são mais lentos que testes com banco em memória.
- Alterar migrations já aplicadas não é seguro; evoluções exigem novas versões incrementais.
