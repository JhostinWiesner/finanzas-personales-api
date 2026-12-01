-- =============================================================================
-- Migración de permisos del rol ADMIN (feature backend-admin-permissions)
-- =============================================================================
-- Para qué sirve:
--   El rol ADMIN deja de tener FINANCE_READ, FINANCE_WRITE y SAVINGS_MANAGE (no usa las
--   funciones de finanzas personales) y recibe el permiso nuevo CATALOG_ADMIN, que habilita
--   solo leer categorías y tipos de cuenta y administrar categorías globales.
--
-- Cuándo correrlo:
--   Una sola vez en cada base de datos que ya exista con el estado anterior, es decir, donde
--   data.sql NO corre (perfil prod: spring.sql.init.mode=never). En dev no hace falta:
--   data.sql ya crea la base con el estado nuevo.
--
-- Qué NO toca:
--   El rol USER conserva FINANCE_READ, FINANCE_WRITE y SAVINGS_MANAGE. Las cuentas y los
--   datos no se modifican. Un ADMIN que además tiene el rol USER sigue usando finanzas por
--   herencia de ese rol.
--
-- Es idempotente: se puede ejecutar más de una vez sin error y sin duplicar filas.
-- Funciona igual en PostgreSQL y en H2 (solo SQL estándar, sin ids escritos a mano).
--
-- Efecto: inmediato. El filtro JWT recarga los roles y permisos de la base en cada petición,
-- así que no hay que invalidar tokens ni reiniciar la aplicación.
-- =============================================================================

-- Nota: las dos inserciones usan LEFT JOIN ... IS NULL en vez de NOT EXISTS (SELECT ...). Es el mismo
-- resultado en PostgreSQL; con NOT EXISTS, en H2 la segunda ejecución de la misma sentencia dentro de una
-- sesión no veía la fila recién insertada y fallaba por clave duplicada (comprobado en AdminMigrationScriptTest).

-- 1. Crear el permiso nuevo si todavía no existe (se ancla en el rol ADMIN: sin ese rol no hace nada).
INSERT INTO permissions (name, description)
SELECT 'CATALOG_ADMIN', 'Permiso para administrar categorías globales y consultar los tipos de cuenta'
FROM roles r
LEFT JOIN permissions p ON p.name = 'CATALOG_ADMIN'
WHERE r.name = 'ADMIN'
  AND p.id IS NULL;

-- 2. Asignarlo al rol ADMIN si todavía no lo tiene.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name = 'CATALOG_ADMIN'
LEFT JOIN role_permissions rp ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.name = 'ADMIN'
  AND rp.role_id IS NULL;

-- 3. Quitarle al rol ADMIN los permisos de finanzas y ahorro.
DELETE FROM role_permissions
WHERE role_id = (SELECT id FROM roles WHERE name = 'ADMIN')
  AND permission_id IN (SELECT id
                        FROM permissions
                        WHERE name IN ('FINANCE_READ', 'FINANCE_WRITE', 'SAVINGS_MANAGE'));
