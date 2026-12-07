-- Catálogos de la aplicación (prod-deploy, RN-03). Sin datos de demo ni ids escritos a mano.
-- El orden de inserción fija los ids de la semilla de dev: no reordenar.

-- Roles
INSERT INTO roles (name) VALUES ('ADMIN');
INSERT INTO roles (name) VALUES ('USER');

-- Permisos
INSERT INTO permissions (name, description) VALUES ('USER_READ', 'Permiso para consultar cuentas de acceso y usuarios');
INSERT INTO permissions (name, description) VALUES ('USER_WRITE', 'Permiso para gestionar usuarios y perfiles');
INSERT INTO permissions (name, description) VALUES ('FINANCE_READ', 'Permiso para consultar cuentas financieras y movimientos');
INSERT INTO permissions (name, description) VALUES ('FINANCE_WRITE', 'Permiso para crear y modificar finanzas');
INSERT INTO permissions (name, description) VALUES ('SAVINGS_MANAGE', 'Permiso para gestionar planes de ahorro y aportes');
INSERT INTO permissions (name, description) VALUES ('ROLES_READ', 'Permiso para consultar roles y permisos');
INSERT INTO permissions (name, description) VALUES ('ROLES_WRITE', 'Permiso para crear, editar y eliminar roles y asignarlos a usuarios');
INSERT INTO permissions (name, description) VALUES ('PERMISSIONS_WRITE', 'Permiso para crear, editar y eliminar permisos');
INSERT INTO permissions (name, description) VALUES ('CATALOG_ADMIN', 'Permiso para administrar categorías globales y consultar los tipos de cuenta');

-- Permisos de cada rol
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'ADMIN' AND p.name IN ('USER_READ', 'USER_WRITE', 'ROLES_READ', 'ROLES_WRITE', 'PERMISSIONS_WRITE', 'CATALOG_ADMIN');
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'USER' AND p.name IN ('FINANCE_READ', 'FINANCE_WRITE', 'SAVINGS_MANAGE');

-- Tipos de cuenta financiera
INSERT INTO financial_account_types (name) VALUES ('Efectivo');
INSERT INTO financial_account_types (name) VALUES ('Cuenta Bancaria');
INSERT INTO financial_account_types (name) VALUES ('Billetera Digital');

-- Categorías globales
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Alimentación', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Transporte', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Nómina / Salario', 'I');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Vivienda', 'G');
INSERT INTO categories (access_account_id, name, type) VALUES (NULL, 'Entretenimiento', 'G');
