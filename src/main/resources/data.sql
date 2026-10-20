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
INSERT INTO permissions (name, description) VALUES ('ROLE_READ', 'Permiso para consultar roles');
INSERT INTO permissions (name, description) VALUES ('ROLE_WRITE', 'Permiso para gestionar roles');
INSERT INTO permissions (name, description) VALUES ('PERMISSION_READ', 'Permiso para consultar permisos');
INSERT INTO permissions (name, description) VALUES ('PERMISSION_WRITE', 'Permiso para gestionar permisos');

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
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.name = 'ADMIN' AND p.name IN ('ROLE_READ', 'ROLE_WRITE', 'PERMISSION_READ', 'PERMISSION_WRITE');

-- =============================================
-- CUENTAS DE ACCESO
-- =============================================
-- Contraseña de ejemplo para las tres cuentas: password
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('admin.sistema@icesi.edu.co', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Carlos Gómez', 'admin.jpg', 'A', '2026-01-15');

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('laura.perez@icesi.edu.co', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Laura Pérez', 'laura.png', 'A', '2026-02-01');

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('mateo.rios@icesi.edu.co', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Mateo Ríos', 'mateo.png', 'A', '2026-02-10');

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
-- PERFILES DE USUARIO
-- =============================================
INSERT INTO user_profiles (access_account_id, academic_program, currency)
VALUES (2, 'Ingeniería de Sistemas', 'COP');

INSERT INTO user_profiles (access_account_id, academic_program, currency)
VALUES (3, 'Diseño de Medios Interactivos', 'COP');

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
INSERT INTO budgets (access_account_id, category_id, month, year, cap_amount)
VALUES (2, 1, 10, 2026, 400000.00);

INSERT INTO budgets (access_account_id, category_id, month, year, cap_amount)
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
VALUES (2, NULL, 1, 99000.00, '2026-10-01', 'Pago automático SmartFit', NULL);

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
    (access_account_id, name, description, target_amount, target_date, is_shared, status)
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
