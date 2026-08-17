INSERT ALL
    INTO tenant (id, nome, ativo)
        VALUES ('unimed-curitiba', 'Unimed Curitiba', 1)
    INTO tenant (id, nome, ativo)
        VALUES ('unimed-florianopolis', 'Unimed Florianópolis', 1)
    INTO tenant (id, nome, ativo)
        VALUES ('unimed-joinville', 'Unimed Joinville', 1)
SELECT 1 FROM dual;

INSERT ALL
    INTO app_user (id, nome, username, password_hash, ativo)
        VALUES (
            1,
            'Administrador',
            'admin',
            '$2y$12$evWZgVQLsWYhRlc3zY2M7.j6hpjfHI4jAo42mbLW8T0narBdJD0Ym',
            1
        )
    INTO app_user (id, nome, username, password_hash, ativo)
        VALUES (
            2,
            'Osvaldo',
            'osvaldo',
            '$2y$12$r0rrq7DdEI4oumMO12VtV.Pu75G3f8xnOxN5.KhaCTz/4VyaR8AyC',
            1
        )
    INTO app_user (id, nome, username, password_hash, ativo)
        VALUES (
            3,
            'Fabricio',
            'fabricio',
            '$2y$12$Kp8PzyLdFGeIHRv.EFIX3O0nwqMCk7zyKU2wHp1NkLgiIKRk1dihm',
            1
        )
    INTO app_user (id, nome, username, password_hash, ativo)
        VALUES (
            4,
            'Daniela',
            'daniela',
            '$2y$12$2.grrsQfORfboMn2UacL9Ofvpy1Lhr4GihaQg4g7eq3FJAaYpzvpi',
            1
        )
SELECT 1 FROM dual;

INSERT ALL
    INTO app_user_role (app_user_id, role_name)
        VALUES (1, 'GLOBAL_ADMIN')
    INTO app_user_role (app_user_id, role_name)
        VALUES (1, 'TENANT_OPERATOR')
    INTO app_user_role (app_user_id, role_name)
        VALUES (2, 'TENANT_OPERATOR')
    INTO app_user_role (app_user_id, role_name)
        VALUES (3, 'TENANT_OPERATOR')
    INTO app_user_role (app_user_id, role_name)
        VALUES (4, 'GLOBAL_ADMIN')
SELECT 1 FROM dual;

INSERT ALL
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (1, 'unimed-curitiba')
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (1, 'unimed-florianopolis')
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (1, 'unimed-joinville')
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (2, 'unimed-curitiba')
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (2, 'unimed-florianopolis')
    INTO app_user_tenant (app_user_id, tenant_id)
        VALUES (3, 'unimed-curitiba')
SELECT 1 FROM dual;

INSERT ALL
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (1, 'Joao da Silva', '10000000108', DATE '1984-02-12', 'joao.silva@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (2, 'Maria Oliveira', '10000000280', DATE '1990-06-25', 'maria.oliveira@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (3, 'Ana Souza', '10000000361', DATE '1978-09-03', 'ana.souza@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (4, 'Carlos Pereira', '10000000442', DATE '1988-11-17', 'carlos.pereira@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (5, 'Juliana Costa', '10000000523', DATE '1995-04-08', 'juliana.costa@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (6, 'Rafael Almeida', '10000000604', DATE '1981-01-29', 'rafael.almeida@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (7, 'Beatriz Santos', '10000000795', DATE '1998-07-14', 'beatriz.santos@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (8, 'Lucas Martins', '10000000876', DATE '1992-03-21', 'lucas.martins@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (9, 'Camila Rocha', '10000000957', DATE '1986-12-05', 'camila.rocha@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (10, 'Pedro Ferreira', '10000001090', DATE '1975-08-19', 'pedro.ferreira@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (11, 'Mariana Lima', '10000001171', DATE '2000-10-11', 'mariana.lima@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (12, 'Gabriel Ribeiro', '10000001252', DATE '1983-05-30', 'gabriel.ribeiro@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (13, 'Larissa Gomes', '10000001333', DATE '1991-02-16', 'larissa.gomes@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (14, 'Thiago Carvalho', '10000001414', DATE '1989-09-27', 'thiago.carvalho@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (15, 'Isabela Barbosa', '10000001503', DATE '1996-01-06', 'isabela.barbosa@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (16, 'Bruno Moreira', '10000001686', DATE '1980-04-23', 'bruno.moreira@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (17, 'Fernanda Nunes', '10000001767', DATE '1993-06-18', 'fernanda.nunes@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (18, 'Eduardo Teixeira', '10000001848', DATE '1972-11-09', 'eduardo.teixeira@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (19, 'Patricia Mendes', '10000001929', DATE '1987-07-31', 'patricia.mendes@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (20, 'Vinicius Novak', '10000002062', DATE '1994-03-15', 'vinicius.novak@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (21, 'Vanessa Correia', '10000002143', DATE '1985-10-02', 'vanessa.correia@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (22, 'Marcelo Freitas', '10000002224', DATE '1979-12-20', NULL)
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (23, 'Renata Cardoso', '10000002305', DATE '1997-05-13', 'renata.cardoso@example.com')
    INTO pessoa (id, nome, cpf, data_nascimento, email)
        VALUES (24, 'Andre Moraes', '10000002496', NULL, NULL)
SELECT 1 FROM dual;

INSERT ALL
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (1, 1, 'unimed-curitiba', 'ABC-123', 'TITULAR', 'ATIVO', DATE '2024-01-10')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (2, 2, 'unimed-curitiba', 'CUR-0002', 'DEPENDENTE', 'ATIVO', DATE '2024-02-15')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (3, 3, 'unimed-curitiba', 'CUR-0003', 'TITULAR', 'INATIVO', DATE '2023-07-03')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (4, 4, 'unimed-curitiba', 'CUR-0004', 'TITULAR', 'ATIVO', DATE '2024-04-20')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (5, 5, 'unimed-curitiba', 'CUR-0005', 'DEPENDENTE', 'ATIVO', DATE '2025-01-08')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (6, 6, 'unimed-curitiba', 'CUR-0006', 'TITULAR', 'ATIVO', DATE '2022-09-12')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (7, 7, 'unimed-curitiba', 'CUR-0007', 'DEPENDENTE', 'INATIVO', DATE '2023-11-27')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (8, 8, 'unimed-curitiba', 'CUR-0008', 'TITULAR', 'ATIVO', DATE '2025-03-14')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (9, 9, 'unimed-curitiba', 'CUR-0009', 'DEPENDENTE', 'ATIVO', DATE '2024-08-19')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (10, 10, 'unimed-curitiba', 'CUR-0010', 'TITULAR', 'INATIVO', DATE '2021-05-04')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (11, 11, 'unimed-curitiba', 'CUR-0011', 'TITULAR', 'ATIVO', DATE '2025-05-22')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (12, 12, 'unimed-curitiba', 'CUR-0012', 'DEPENDENTE', 'ATIVO', DATE '2023-02-01')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (13, 13, 'unimed-curitiba', 'CUR-0013', 'TITULAR', 'ATIVO', DATE '2026-01-10')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (14, 14, 'unimed-curitiba', 'CUR-0014', 'DEPENDENTE', 'INATIVO', DATE '2022-06-17')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (15, 15, 'unimed-curitiba', 'CUR-0015', 'TITULAR', 'ATIVO', DATE '2024-10-09')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (16, 16, 'unimed-curitiba', 'CUR-0016', 'TITULAR', 'ATIVO', DATE '2023-04-28')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (17, 17, 'unimed-curitiba', 'CUR-0017', 'DEPENDENTE', 'ATIVO', DATE '2025-07-07')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (18, 18, 'unimed-curitiba', 'CUR-0018', 'TITULAR', 'INATIVO', DATE '2020-12-11')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (19, 19, 'unimed-curitiba', 'CUR-0019', 'DEPENDENTE', 'ATIVO', DATE '2025-09-23')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (20, 20, 'unimed-curitiba', 'CUR-0020', 'TITULAR', 'ATIVO', DATE '2026-02-02')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (21, 21, 'unimed-curitiba', 'CUR-0021', 'DEPENDENTE', 'ATIVO', DATE '2024-06-30')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (22, 1, 'unimed-florianopolis', 'ABC-123', 'TITULAR', 'ATIVO', DATE '2025-01-10')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (23, 2, 'unimed-florianopolis', 'FLN-0002', 'DEPENDENTE', 'INATIVO', DATE '2023-01-12')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (24, 10, 'unimed-florianopolis', 'FLN-0003', 'TITULAR', 'ATIVO', DATE '2024-03-05')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (25, 11, 'unimed-florianopolis', 'FLN-0004', 'DEPENDENTE', 'ATIVO', DATE '2025-02-18')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (26, 12, 'unimed-florianopolis', 'FLN-0005', 'TITULAR', 'ATIVO', DATE '2022-08-24')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (27, 13, 'unimed-florianopolis', 'FLN-0006', 'DEPENDENTE', 'INATIVO', DATE '2021-11-02')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (28, 14, 'unimed-florianopolis', 'FLN-0007', 'TITULAR', 'ATIVO', DATE '2025-04-16')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (29, 15, 'unimed-florianopolis', 'FLN-0008', 'DEPENDENTE', 'ATIVO', DATE '2024-09-09')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (30, 16, 'unimed-florianopolis', 'FLN-0009', 'TITULAR', 'INATIVO', DATE '2020-03-19')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (31, 17, 'unimed-florianopolis', 'FLN-0010', 'DEPENDENTE', 'ATIVO', DATE '2026-03-21')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (32, 22, 'unimed-florianopolis', 'FLN-0011', 'TITULAR', 'ATIVO', DATE '2023-12-01')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (33, 23, 'unimed-florianopolis', 'FLN-0012', 'DEPENDENTE', 'ATIVO', DATE '2025-06-13')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (34, 3, 'unimed-joinville', 'ABC-123', 'TITULAR', 'ATIVO', DATE '2024-05-11')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (35, 4, 'unimed-joinville', 'JVE-0002', 'DEPENDENTE', 'ATIVO', DATE '2023-03-20')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (36, 5, 'unimed-joinville', 'JVE-0003', 'TITULAR', 'INATIVO', DATE '2022-10-15')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (37, 6, 'unimed-joinville', 'JVE-0004', 'DEPENDENTE', 'ATIVO', DATE '2025-08-03')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (38, 18, 'unimed-joinville', 'JVE-0005', 'TITULAR', 'ATIVO', DATE '2024-02-26')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (39, 19, 'unimed-joinville', 'JVE-0006', 'DEPENDENTE', 'INATIVO', DATE '2021-07-14')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (40, 20, 'unimed-joinville', 'JVE-0007', 'TITULAR', 'ATIVO', DATE '2026-04-01')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (41, 21, 'unimed-joinville', 'JVE-0008', 'DEPENDENTE', 'ATIVO', DATE '2025-10-22')
    INTO beneficiario (id, pessoa_id, tenant_id, matricula, tipo, status, data_adesao)
        VALUES (42, 24, 'unimed-joinville', 'JVE-0009', 'TITULAR', 'ATIVO', NULL)
SELECT 1 FROM dual;
