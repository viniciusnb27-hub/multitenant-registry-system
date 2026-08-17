CREATE SEQUENCE app_user_seq
    START WITH 5
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE SEQUENCE pessoa_seq
    START WITH 25
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE SEQUENCE beneficiario_seq
    START WITH 43
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE TABLE tenant (
    id         VARCHAR2(64 CHAR)                    NOT NULL,
    nome       VARCHAR2(150 CHAR)                   NOT NULL,
    ativo      NUMBER(1, 0) DEFAULT 1               NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    updated_at TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT pk_tenant PRIMARY KEY (id),
    CONSTRAINT ck_tenant_id_format CHECK (
        REGEXP_LIKE(id, '^[a-z0-9]+(-[a-z0-9]+)*$', 'c')
    ),
    CONSTRAINT ck_tenant_nome CHECK (TRIM(nome) IS NOT NULL),
    CONSTRAINT ck_tenant_ativo CHECK (ativo IN (0, 1))
);

CREATE TABLE app_user (
    id            NUMBER(19, 0)                       NOT NULL,
    nome          VARCHAR2(150 CHAR)                   NOT NULL,
    username      VARCHAR2(100 CHAR)                   NOT NULL,
    password_hash VARCHAR2(100 CHAR)                   NOT NULL,
    ativo         NUMBER(1, 0) DEFAULT 1               NOT NULL,
    created_at    TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    updated_at    TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT pk_app_user PRIMARY KEY (id),
    CONSTRAINT uk_app_user_username UNIQUE (username),
    CONSTRAINT ck_app_user_nome CHECK (TRIM(nome) IS NOT NULL),
    CONSTRAINT ck_app_user_username CHECK (
        username = TRIM(username) AND TRIM(username) IS NOT NULL
    ),
    CONSTRAINT ck_app_user_password_hash CHECK (TRIM(password_hash) IS NOT NULL),
    CONSTRAINT ck_app_user_ativo CHECK (ativo IN (0, 1))
);

CREATE TABLE app_user_role (
    app_user_id NUMBER(19, 0)     NOT NULL,
    role_name   VARCHAR2(32 CHAR) NOT NULL,
    CONSTRAINT pk_app_user_role PRIMARY KEY (app_user_id, role_name),
    CONSTRAINT fk_app_user_role_user FOREIGN KEY (app_user_id)
        REFERENCES app_user (id),
    CONSTRAINT ck_app_user_role_name CHECK (
        role_name IN ('GLOBAL_ADMIN', 'TENANT_OPERATOR')
    )
);

CREATE TABLE app_user_tenant (
    app_user_id NUMBER(19, 0)   NOT NULL,
    tenant_id   VARCHAR2(64 CHAR) NOT NULL,
    CONSTRAINT pk_app_user_tenant PRIMARY KEY (app_user_id, tenant_id),
    CONSTRAINT fk_app_user_tenant_user FOREIGN KEY (app_user_id)
        REFERENCES app_user (id),
    CONSTRAINT fk_app_user_tenant_tenant FOREIGN KEY (tenant_id)
        REFERENCES tenant (id)
);

CREATE TABLE pessoa (
    id              NUMBER(19, 0)                       NOT NULL,
    nome            VARCHAR2(150 CHAR)                  NOT NULL,
    cpf             VARCHAR2(11 CHAR)                   NOT NULL,
    data_nascimento DATE,
    email           VARCHAR2(254 CHAR),
    version         NUMBER(19, 0) DEFAULT 0              NOT NULL,
    created_at      TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    updated_at      TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT pk_pessoa PRIMARY KEY (id),
    CONSTRAINT uk_pessoa_cpf UNIQUE (cpf),
    CONSTRAINT ck_pessoa_nome CHECK (
        TRIM(nome) IS NOT NULL AND LENGTH(TRIM(nome)) BETWEEN 2 AND 150
    ),
    CONSTRAINT ck_pessoa_cpf CHECK (
        REGEXP_LIKE(cpf, '^[0-9]{11}$', 'c')
    ),
    CONSTRAINT ck_pessoa_version CHECK (version >= 0)
);

CREATE TABLE beneficiario (
    id           NUMBER(19, 0)                       NOT NULL,
    pessoa_id    NUMBER(19, 0)                       NOT NULL,
    tenant_id    VARCHAR2(64 CHAR)                   NOT NULL,
    matricula    VARCHAR2(64 CHAR)                   NOT NULL,
    tipo         VARCHAR2(16 CHAR)                   NOT NULL,
    status       VARCHAR2(16 CHAR)                   NOT NULL,
    data_adesao  DATE,
    version      NUMBER(19, 0) DEFAULT 0              NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    updated_at   TIMESTAMP(6) WITH TIME ZONE DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT pk_beneficiario PRIMARY KEY (id),
    CONSTRAINT fk_beneficiario_pessoa FOREIGN KEY (pessoa_id)
        REFERENCES pessoa (id),
    CONSTRAINT fk_beneficiario_tenant FOREIGN KEY (tenant_id)
        REFERENCES tenant (id),
    CONSTRAINT uk_beneficiario_tenant_matricula UNIQUE (tenant_id, matricula),
    CONSTRAINT ck_beneficiario_matricula CHECK (
        TRIM(matricula) IS NOT NULL
        AND matricula = UPPER(TRIM(matricula))
    ),
    CONSTRAINT ck_beneficiario_tipo CHECK (tipo IN ('TITULAR', 'DEPENDENTE')),
    CONSTRAINT ck_beneficiario_status CHECK (status IN ('ATIVO', 'INATIVO')),
    CONSTRAINT ck_beneficiario_version CHECK (version >= 0)
);

CREATE INDEX idx_pessoa_nome
    ON pessoa (nome);

CREATE INDEX idx_beneficiario_tenant
    ON beneficiario (tenant_id);

CREATE INDEX idx_beneficiario_tenant_status
    ON beneficiario (tenant_id, status);

CREATE INDEX idx_beneficiario_pessoa
    ON beneficiario (pessoa_id);
