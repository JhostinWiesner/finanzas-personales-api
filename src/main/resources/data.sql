-- =============================================
-- ROLES
-- =============================================
INSERT INTO roles (name) VALUES ('ADMIN');
INSERT INTO roles (name) VALUES ('USER');

-- =============================================
-- PERMISOS
-- =============================================
INSERT INTO permissions (name, description) VALUES ('USER_READ', 'Permiso para consultar cuentas de acceso y usuarios');
INSERT INTO permissions (name, description) VALUES ('USER_WRITE', 'Permiso para gestionar usuarios y perfiles');
INSERT INTO permissions (name, description) VALUES ('FINANCE_READ', 'Permiso para consultar cuentas financieras y movimientos');
INSERT INTO permissions (name, description) VALUES ('FINANCE_WRITE', 'Permiso para crear y modificar finanzas');
INSERT INTO permissions (name, description) VALUES ('SAVINGS_MANAGE', 'Permiso para gestionar planes de ahorro y aportes');
INSERT INTO permissions (name, description) VALUES ('ROLES_READ', 'Permiso para consultar roles y permisos');
INSERT INTO permissions (name, description) VALUES ('ROLES_WRITE', 'Permiso para crear, editar y eliminar roles y asignarlos a usuarios');
INSERT INTO permissions (name, description) VALUES ('PERMISSIONS_WRITE', 'Permiso para crear, editar y eliminar permisos');

-- =============================================
-- ROLE_PERMISSIONS
-- =============================================
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 1);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 2);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 3);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 4);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 5);

INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 3);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 4);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 5);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'ADMIN' AND p.name IN ('ROLES_READ', 'ROLES_WRITE', 'PERMISSIONS_WRITE');

-- =============================================
-- CUENTAS DE ACCESO
-- =============================================
-- Contraseña de ejemplo para las tres cuentas: password123
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('admin.sistema@icesi.edu.co', '$2a$12$BAUxatW.H4o8l7ka/L/VCepGBBjnUnklObN06IGPyyyhHm7o5J3r2', 'Carlos Gómez', 'https://example.com/avatars/admin.jpg', 'A', '2026-01-15');

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('laura.perez@icesi.edu.co', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Laura Pérez', 'https://example.com/avatars/laura.png', 'A', '2026-02-01');

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('mateo.rios@icesi.edu.co', '$2a$12$GXt7W7MX0VKPoVRO.HrClOFP3nUVyCD9KhDAgCa5SdB82DpMdQT8.', 'Mateo Ríos', 'https://example.com/avatars/mateo.png', 'A', '2026-02-10');

-- =============================================
-- ACCESS_ACCOUNT_ROLES
-- =============================================
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (1, 1);

INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (2, 2);
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (3, 2);

-- =============================================
-- PROGRAMAS ACADÉMICOS
-- =============================================
INSERT INTO academic_programs (name) VALUES ('Ingeniería de Sistemas');
INSERT INTO academic_programs (name) VALUES ('Diseño de Medios Interactivos');
INSERT INTO academic_programs (name) VALUES ('Ingeniería Industrial');
INSERT INTO academic_programs (name) VALUES ('Administración de Empresas');
INSERT INTO academic_programs (name) VALUES ('Economía y Negocios Internacionales');

-- =============================================
-- MONEDAS
-- =============================================
INSERT INTO currencies (code, name, symbol) VALUES ('COP', 'Peso colombiano', '$');
INSERT INTO currencies (code, name, symbol) VALUES ('USD', 'Dólar estadounidense', 'US$');
INSERT INTO currencies (code, name, symbol) VALUES ('EUR', 'Euro', '€');

-- =============================================
-- CONFIGURACIÓN DE USUARIO
-- =============================================
INSERT INTO user_settings (access_account_id, academic_program_id, currency_code)
VALUES (2, (SELECT id FROM academic_programs WHERE name = 'Ingeniería de Sistemas'), 'COP');

INSERT INTO user_settings (access_account_id, academic_program_id, currency_code)
VALUES (3, (SELECT id FROM academic_programs WHERE name = 'Diseño de Medios Interactivos'), 'COP');

-- =============================================
-- TIPOS DE CUENTA FINANCIERA
-- =============================================
INSERT INTO financial_account_types (name) VALUES ('Efectivo');
INSERT INTO financial_account_types (name) VALUES ('Cuenta Bancaria');
INSERT INTO financial_account_types (name) VALUES ('Billetera Digital');

-- =============================================
-- CUENTAS FINANCIERAS
-- =============================================
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 1, 'Bolsillo Efectivo', 150000.00, 'A');

INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 3, 'Nequi Personal', 500000.00, 'A');

INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (3, 2, 'Cuenta Ahorros Bancolombia', 1200000.00, 'A');

-- =============================================
-- CATEGORÍAS
-- =============================================
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Alimentación', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Transporte', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Nómina / Salario', 'I');

INSERT INTO categories (access_account_id, name, type)
VALUES (2, 'Gimnasio y Deporte', 'G');

INSERT INTO categories (access_account_id, name, type)
VALUES (3, 'Suscripciones Streaming', 'G');

-- =============================================
-- PRESUPUESTOS
-- =============================================
INSERT INTO budgets (access_account_id, category_id, budget_month, budget_year, cap_amount)
VALUES (2, 1, 10, 2026, 400000.00);

INSERT INTO budgets (access_account_id, category_id, budget_month, budget_year, cap_amount)
VALUES (2, 4, 10, 2026, 120000.00);

-- =============================================
-- TRANSACCIONES RECURRENTES
-- =============================================
INSERT INTO recurring_transactions
    (financial_account_id, category_id, name, description, amount, frequency, cutoff_date, next_date, status)
VALUES (2, 4, 'Membresía Gimnasio', 'Pago mensual SmartFit', 99000.00, 'M', '2026-10-01', '2026-11-01', 'A');

INSERT INTO recurring_transactions
    (financial_account_id, category_id, name, description, amount, frequency, cutoff_date, next_date, status)
VALUES (3, 5, 'Suscripción Spotify', 'Plan familiar mensual', 26900.00, 'M', '2026-10-05', '2026-11-05', 'A');

-- =============================================
-- TRANSACCIONES
-- =============================================
INSERT INTO transactions
    (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (1, 1, NULL, 35000.00, '2026-10-02', 'Almuerzo Cafetería Icesi', 'recibo01.jpg');

INSERT INTO transactions
    (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, (SELECT category_id FROM recurring_transactions WHERE id = 1), 1, 99000.00, '2026-10-01', 'Pago automático SmartFit', NULL);

-- =============================================
-- DEUDAS
-- =============================================
INSERT INTO debts
    (access_account_id, counterparty, type, total_amount, origin_date, due_date, description, status)
VALUES (2, 'Carlos Ruiz', 'D', 80000.00, '2026-09-15', '2026-10-15',
       'Préstamo fotocopias proyecto', 'P');

INSERT INTO debts
    (access_account_id, counterparty, type, total_amount, origin_date, due_date, description, status)
VALUES (3, 'Andrés López', 'A', 150000.00, '2026-09-20', '2026-10-30',
       'Cuota trabajo en grupo', 'P');

-- =============================================
-- PAGOS DE DEUDAS
-- =============================================
INSERT INTO debt_payments (debt_id, amount, date)
VALUES (1, 30000.00, '2026-10-01');

-- =============================================
-- PLANES DE AHORRO
-- =============================================
INSERT INTO savings_plans
    (owner_id, name, description, target_amount, target_date, is_shared, status)
VALUES (2, 'Viaje Brasil 2027', 'Ahorro para Misión Académica', 2500000.00,
       '2027-06-15', 'S', 'A');

-- =============================================
-- PARTICIPANTES DEL PLAN
-- =============================================
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (1, 2, 'accepted');

INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (1, 3, 'accepted');

-- =============================================
-- APORTES AL PLAN
-- =============================================
INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
VALUES (1, 2, 200000.00, '2026-10-03', 'A');

INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
VALUES (2, 3, 150000.00, '2026-10-04', 'A');

-- =============================================
-- auth-jwt: cuenta USER inactiva para probar el rechazo de login (CA-06, CA-30)
-- Contraseña: password123
-- =============================================
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('camilo.inactivo@icesi.edu.co', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Camilo Inactivo', NULL, 'I', '2026-03-01');

INSERT INTO access_account_roles (access_account_id, role_id)
SELECT a.id, r.id FROM access_accounts a, roles r
WHERE a.email = 'camilo.inactivo@icesi.edu.co' AND r.name = 'USER';

-- =============================================
-- ESCENARIOS DE MOVIMIENTOS (transactions T10)
-- =============================================
-- Usuario sin roles para probar 403. Contraseña: password123
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('sin.permisos@icesi.edu.co', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Usuario Sin Permisos', NULL, 'A', '2026-02-15');

-- Cuenta archivada de Laura (cuenta de acceso 2), con un movimiento de septiembre
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 1, 'Cuenta Archivada', 50000.00, 'R');

INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (
    (SELECT id FROM financial_accounts WHERE name = 'Cuenta Archivada'),
    2, NULL, 10000.00, '2026-09-15', 'Movimiento en cuenta archivada', NULL
);
