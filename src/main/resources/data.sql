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
INSERT INTO permissions (name, description) VALUES ('CATALOG_ADMIN', 'Permiso para administrar categorías globales y consultar los tipos de cuenta');

-- =============================================
-- ROLE_PERMISSIONS
-- =============================================
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 1);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (1, 2);

INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 3);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 4);
INSERT INTO role_permissions (role_id, permission_id)
VALUES (2, 5);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'ADMIN' AND p.name IN ('ROLES_READ', 'ROLES_WRITE', 'PERMISSIONS_WRITE', 'CATALOG_ADMIN');

-- =============================================
-- FECHA BASE
-- =============================================
-- Todas las fechas se calculan desde hoy para que la demo siempre tenga datos recientes. Se usa la zona de
-- negocio: CURRENT_DATE tomaría la del servidor y, en uno en UTC, crearía movimientos "futuros".
SET @TODAY = CAST(CURRENT_TIMESTAMP AT TIME ZONE 'America/Bogota' AS DATE);

-- =============================================
-- CUENTAS DE ACCESO
-- =============================================
-- Contraseña de todas las cuentas de ejemplo: password123
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('admin@example.com', '$2a$12$BAUxatW.H4o8l7ka/L/VCepGBBjnUnklObN06IGPyyyhHm7o5J3r2', 'Carlos Gómez', 'https://example.com/avatars/admin.jpg', 'A', DATEADD(MONTH, -15, @TODAY));

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('laura.perez@example.com', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Laura Pérez', 'https://example.com/avatars/laura.png', 'A', DATEADD(MONTH, -14, @TODAY));

INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('mateo.rios@example.com', '$2a$12$GXt7W7MX0VKPoVRO.HrClOFP3nUVyCD9KhDAgCa5SdB82DpMdQT8.', 'Mateo Ríos', 'https://example.com/avatars/mateo.png', 'A', DATEADD(MONTH, -13, @TODAY));

-- Cuenta inactiva, para el rechazo del login
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('camilo.inactivo@example.com', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Camilo Inactivo', NULL, 'I', DATEADD(MONTH, -12, @TODAY));

-- Cuenta activa sin roles, para los 403
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('sin.permisos@example.com', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Usuario Sin Permisos', NULL, 'A', DATEADD(MONTH, -12, @TODAY));

-- =============================================
-- ACCESS_ACCOUNT_ROLES
-- =============================================
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (1, 1);
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (2, 2);
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (3, 2);
INSERT INTO access_account_roles (access_account_id, role_id)
VALUES (4, 2);

-- =============================================
-- MONEDA BASE
-- =============================================
INSERT INTO user_settings (access_account_id, currency_code)
VALUES (2, 'COP');
INSERT INTO user_settings (access_account_id, currency_code)
VALUES (3, 'COP');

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
VALUES (2, 1, 'Bolsillo Efectivo', 1500000.00, 'A');
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 3, 'Nequi Personal', 2500000.00, 'A');
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (3, 2, 'Cuenta Ahorros Bancolombia', 1200000.00, 'A');
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 1, 'Cuenta Archivada', 50000.00, 'R');

-- =============================================
-- CATEGORÍAS
-- =============================================
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Alimentación', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Transporte', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Nómina / Salario', 'I');
INSERT INTO categories (access_account_id, name, type) VALUES (2, 'Gimnasio y Deporte', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (3, 'Suscripciones Streaming', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Vivienda', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Entretenimiento', 'G');

-- =============================================
-- PRESUPUESTOS DEL MES EN CURSO
-- =============================================
-- Con los gastos de Laura quedan: Alimentación por superarse (85 %), Gimnasio superado y Transporte en orden.
INSERT INTO budgets (access_account_id, category_id, budget_month, budget_year, cap_amount)
VALUES (2, 1, EXTRACT(MONTH FROM @TODAY), EXTRACT(YEAR FROM @TODAY), 400000.00);
INSERT INTO budgets (access_account_id, category_id, budget_month, budget_year, cap_amount)
VALUES (2, 4, EXTRACT(MONTH FROM @TODAY), EXTRACT(YEAR FROM @TODAY), 80000.00);
INSERT INTO budgets (access_account_id, category_id, budget_month, budget_year, cap_amount)
VALUES (2, 2, EXTRACT(MONTH FROM @TODAY), EXTRACT(YEAR FROM @TODAY), 250000.00);

-- =============================================
-- TRANSACCIONES RECURRENTES
-- =============================================
-- Gimnasio atrasado, internet por vencer esta semana y Spotify más adelante.
INSERT INTO recurring_transactions
    (financial_account_id, category_id, name, description, amount, frequency, cutoff_date, next_date, status)
VALUES (2, 4, 'Membresía Gimnasio', 'Pago mensual del gimnasio', 99000.00, 'M', DATEADD(MONTH, -1, DATEADD(DAY, -3, @TODAY)), DATEADD(DAY, -3, @TODAY), 'A');
INSERT INTO recurring_transactions
    (financial_account_id, category_id, name, description, amount, frequency, cutoff_date, next_date, status)
VALUES (3, 5, 'Suscripción Spotify', 'Plan familiar mensual', 26900.00, 'M', DATEADD(MONTH, -1, DATEADD(DAY, 12, @TODAY)), DATEADD(DAY, 12, @TODAY), 'A');
INSERT INTO recurring_transactions
    (financial_account_id, category_id, name, description, amount, frequency, cutoff_date, next_date, status)
VALUES (2, 6, 'Internet del hogar', 'Plan de fibra óptica', 85000.00, 'M', DATEADD(MONTH, -1, DATEADD(DAY, 4, @TODAY)), DATEADD(DAY, 4, @TODAY), 'A');

-- =============================================
-- MOVIMIENTOS DEL MES EN CURSO
-- =============================================
-- La fecha se acota a hoy: el día 1 todos caen hoy.
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (1, 1, NULL, 35000.00, LEAST(DATEADD(DAY, 1, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Almuerzo', 'recibo01.jpg');
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 4, 1, 99000.00, LEAST(DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Mensualidad del gimnasio', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 3, NULL, 3200000.00, LEAST(DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Salario', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 6, NULL, 900000.00, LEAST(DATEADD(DAY, 2, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Arriendo', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 1, NULL, 305000.00, LEAST(DATEADD(DAY, 3, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Mercado', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 2, NULL, 90000.00, LEAST(DATEADD(DAY, 4, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Recarga de transporte', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (2, 7, NULL, 60000.00, LEAST(DATEADD(DAY, 5, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Cine', NULL);

-- =============================================
-- HISTORIA DE LOS 11 MESES ANTERIORES (X = meses atrás)
-- =============================================
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 3, NULL, 3200000.00, DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Salario', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 6, NULL, 900000.00, DATEADD(DAY, 2, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Arriendo', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 1, NULL, 180000.00 + MOD(X * 3, 5) * 10000, DATEADD(DAY, 6, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Mercado', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 1, 1, NULL, 60000.00 + MOD(X, 4) * 15000, DATEADD(DAY, 17, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Comidas fuera de casa', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 2, NULL, 80000.00 + MOD(X, 5) * 8000, DATEADD(DAY, 9, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Recarga de transporte', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 4, 1, 99000.00, DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Mensualidad del gimnasio', NULL
FROM SYSTEM_RANGE(1, 11);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 2, 7, NULL, 70000.00 + MOD(X * 7, 6) * 12000, DATEADD(DAY, 20, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Salidas y entretenimiento', NULL
FROM SYSTEM_RANGE(1, 11);

-- Mateo: tres meses
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (3, 3, NULL, 2500000.00, LEAST(DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Salario', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (3, 5, 2, 26900.00, LEAST(DATEADD(DAY, 1, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Spotify', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (3, 1, NULL, 210000.00, LEAST(DATEADD(DAY, 2, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'Mercado', NULL);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 3, 3, NULL, 2500000.00, DATEADD(DAY, 0, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Salario', NULL
FROM SYSTEM_RANGE(1, 2);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 3, 5, 2, 26900.00, DATEADD(DAY, 4, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Spotify', NULL
FROM SYSTEM_RANGE(1, 2);
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
SELECT 3, 1, NULL, 190000.00 + X * 12000, DATEADD(DAY, 11, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'Mercado', NULL
FROM SYSTEM_RANGE(1, 2);

-- Movimiento en la cuenta archivada de Laura
INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (4, 2, NULL, 10000.00, DATEADD(MONTH, -2, @TODAY), 'Movimiento en cuenta archivada', NULL);

-- =============================================
-- DEUDAS
-- =============================================
-- Laura: una vencida y una que vence pronto. Mateo: una por cobrar.
INSERT INTO debts (access_account_id, counterparty, type, total_amount, origin_date, due_date, description, status)
VALUES (2, 'Carlos Ruiz', 'D', 80000.00, DATEADD(DAY, -40, @TODAY), DATEADD(DAY, -5, @TODAY), 'Préstamo para útiles', 'P');
INSERT INTO debts (access_account_id, counterparty, type, total_amount, origin_date, due_date, description, status)
VALUES (3, 'Andrés López', 'A', 150000.00, DATEADD(DAY, -20, @TODAY), DATEADD(DAY, 20, @TODAY), 'Cena compartida', 'P');
INSERT INTO debts (access_account_id, counterparty, type, total_amount, origin_date, due_date, description, status)
VALUES (2, 'Sofía Martínez', 'A', 200000.00, DATEADD(DAY, -15, @TODAY), DATEADD(DAY, 10, @TODAY), 'Boletas del concierto', 'P');

INSERT INTO debt_payments (debt_id, amount, date)
VALUES (1, 30000.00, DATEADD(DAY, -20, @TODAY));

-- =============================================
-- PLANES DE AHORRO
-- =============================================
INSERT INTO savings_plans (owner_id, name, description, target_amount, target_date, is_shared, status)
VALUES (2, 'Viaje a Brasil', 'Vacaciones del próximo año', 2500000.00, DATEADD(MONTH, 6, @TODAY), 'S', 'A');
INSERT INTO savings_plans (owner_id, name, description, target_amount, target_date, is_shared, status)
VALUES (2, 'Fondo de emergencia', 'Seis meses de gastos', 6000000.00, DATEADD(MONTH, 12, @TODAY), 'N', 'A');
INSERT INTO savings_plans (owner_id, name, description, target_amount, target_date, is_shared, status)
VALUES (2, 'Regalo de grupo', 'Regalo de cumpleaños entre amigos', 600000.00, DATEADD(MONTH, 3, @TODAY), 'S', 'A');

-- =============================================
-- PARTICIPANTES DE LOS PLANES
-- =============================================
-- Mateo tiene pendiente la invitación al tercer plan.
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (1, 2, 'accepted');
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (1, 3, 'accepted');
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (2, 2, 'accepted');
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (3, 2, 'accepted');
INSERT INTO plan_participants (plan_id, access_account_id, status)
VALUES (3, 3, 'invited');

-- =============================================
-- APORTES
-- =============================================
INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
VALUES (1, 2, 200000.00, LEAST(DATEADD(DAY, 2, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'A');
INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
VALUES (2, 3, 150000.00, LEAST(DATEADD(DAY, 3, CAST(DATE_TRUNC(MONTH, @TODAY) AS DATE)), @TODAY), 'A');
INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
SELECT 1, 2, 100000.00, DATEADD(DAY, 3, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'A'
FROM SYSTEM_RANGE(1, 8);
INSERT INTO plan_contributions (plan_participant_id, financial_account_id, amount, date, status)
SELECT 3, 2, 150000.00, DATEADD(DAY, 5, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), 'A'
FROM SYSTEM_RANGE(1, 8);
