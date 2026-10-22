# Finanzas Personales — Universidad Icesi

Proyecto de la asignatura **Computación en Internet 2**.

Plataforma web para que la comunidad Icesi (estudiantes y colaboradores) registre sus ingresos y gastos, presupueste su mes, controle sus deudas y lleve planes de ahorro — incluidos planes compartidos donde varias personas aportan a una misma meta.

## Stack técnico

- **Java 17**
- **Spring Boot 4.1.1** (Web, Data JPA, Validation)
- **PostgreSQL** como motor de base de datos
- **Maven** como gestor de dependencias

## Estructura del proyecto

```
finanzas-personales/
├── docs/                        # Modelo relacional (MR) y documentación de diseño
│   ├── modelo_datos.md
│   └── modelo_relacional.pdf
├── src/
│   ├── main/
│   │   ├── java/com/icesi/  # Código fuente
│   │   └── resources/
│   │       ├── application.properties              # Configuración de la app y la BD
│   │       ├── static/                              # Recursos estáticos
│   │       └── templates/                            # Plantillas (si se usan)
│   └── test/
│       └── java/com/icesi/   # Pruebas
├── pom.xml
└── .gitignore
```

## Modelo de datos

La carpeta [`docs/`](./docs) contiene:

- **`modelo_datos.md`**: documentación de las decisiones de diseño detrás de cada módulo, y el listado de reglas de negocio que **no quedan reforzadas por la base de datos** y que hay que implementar en el código (validaciones, autorizaciones, etc.). Es lectura obligatoria antes de empezar a programar cualquier módulo.
- **`modelo_relacional.pdf`**: diagrama del modelo relacional de la base de datos, incluyendo las relaciones entre las tablas.

## Cómo levantar el proyecto localmente

1. Tener PostgreSQL corriendo localmente (o vía Docker) y crear una base de datos:
   ```sql
   CREATE DATABASE finanzas_personales;
   ```
2. Ajustar las credenciales en `src/main/resources/application.properties` a tu entorno local (usuario, contraseña, puerto), o crear un `application-local.properties` (ya está ignorado por git) para no exponer credenciales propias.
3. Compilar y correr:
   ```bash
   ./mvnw spring-boot:run
   ```
   (o `mvn spring-boot:run` si no se agrega el Maven Wrapper al repo).

## Taller 3 — Parte C: roles y permisos

Esta rama contiene únicamente la asignación de roles y permisos: CRUD de ambos recursos, asociación/retiro de permisos a roles y autorización mediante `@PreAuthorize`. La autenticación, registro y gestión de usuarios pertenecen a las demás partes del equipo y se integran como dependencias compartidas.

- `/mvc/admin/roles`: listar, crear, actualizar, eliminar y asociar/quitar permisos.
- `/mvc/admin/permissions`: listar, crear, actualizar y eliminar permisos.

Los formularios usan `th:action` para conservar la protección CSRF de Spring Security.

### Pruebas y empaquetado

Ejecutar las pruebas con `./mvnw test` (o `mvn test`) y generar el WAR con `./mvnw package`. El archivo resultante en `target/` se puede desplegar en Apache Tomcat.

## Convenciones del equipo

### Ramas

- `main` — código estable, siempre debe poder compilar y ejecutarse.
- `develop` — rama de integración antes de pasar a `main` (si el equipo lo considera necesario).
- Ramas de trabajo con prefijo por tipo:
  - `feature/nombre-corto` — nueva funcionalidad (ej. `feature/registro-movimientos`)
  - `fix/nombre-corto` — corrección de errores
  - `docs/nombre-corto` — cambios solo de documentación

### Commits

Formato tipo [Conventional Commits](https://www.conventionalcommits.org/):
```
tipo: descripción corta en presente

feat: agregar endpoint de creación de movimientos
fix: corregir cálculo de saldo en cuentas archivadas
docs: actualizar README con instrucciones de despliegue
refactor: extraer lógica de validación de correo institucional
test: agregar pruebas para cierre automático de deudas
```

Tipos más comunes: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`.

### Pull Requests

- Un PR por funcionalidad o corrección, no mezclar varias cosas no relacionadas.
- Título del PR igual de claro que un commit (`feat: registro de deudas y abonos`).
- Al menos una aprobación de otro integrante antes de mergear a `main` (o `develop`).
- Antes de pedir revisión: que compile, y si hay pruebas, que pasen.
- Quien revisa comenta directamente sobre las líneas del código en GitHub, no solo aprueba a ciegas.

## Integrantes

| Nombre | GitHub |
|---|---|
| Daniel Nastul | [@usuario](https://github.com/XxcassianxX) |
| Juan José Aponza | [@usuario](https://github.com/JuanJoe-18) |
| Jhostin Wiesner | [@usuario](https://github.com/JhostinWiesner) |


## Consideraciones del profe:

- Mantener escritura del modelo e implementación e inglés.
- La url de foto con varchar 255 puede que se les quede corto.
- La tabla perfil_usuario se empezaría a repetir el mismo programa académico muchas veces, normalizar la tabla, pueden cambiar el nombre de la tabla a configuración_usuario.
- Tener cuidado en la tabla cuenta_financiera, en la columna saldo inicial, ya que a niveld de lógica, cada vez que haya una transacción tendremos que actualizar 2 tablas, no solo una, puede generar una sobrecarga.
- El monto puede ser un valor negativo?. Puede tener decimales? Tomar decisión respecto a ello.
- Cada movimiento tendría una imagen de soporte?.
- Un movimiento recurrente también es un movimiento, tener cuidado como plantean la relacion de un movimiento y movimiento_recurrente ya que puede generaar inconsistencias sobre cuánto es el saldo del usuario. Un monto actualizado en una tabla podría reflejar una relidad  distinta.
- Me preocupa la nomenclatura UF, representa que en la columna categoría id, la categoría sería unica? Y si una categoría como  "Movilidad" se comparte entre diferentes usuarios?.
- Especificar con más claridad por qué en la tabla plan_ahorro se requiere el id de la cuenta de acceso id, poner un nombre más claro.
