# Taller 3 MVC Security Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implementar exclusivamente la parte C del Taller 3: roles y permisos.

**Architecture:** Spring MVC delegará en los servicios y repositorios JPA de roles y permisos. La autenticación será provista por la integración compartida del equipo; estas rutas aplicarán autorización por permisos.

**Tech Stack:** Java 17, Spring Boot 4.1.1, Spring MVC, Spring Data JPA, Spring Security, Thymeleaf, JUnit 5, Mockito.

**Spec:** `docs/superpowers/specs/2026-10-20-taller-3-mvc-security-design.md`

## Global Constraints

- Las rutas de roles y permisos exigirán autenticación mediante la configuración compartida.
- Cada POST debe redirigir y cada formulario Thymeleaf debe usar `th:action`.
- Mantener el empaquetado WAR para Tomcat.

## Review Focus

- Cuenta inactiva: debe rechazarse durante autenticación.
- Usuario sin roles o permiso: debe recibir 403 y no ver acciones protegidas.
- Repetición de correo, rol o permiso: debe producir error de validación.
- Eliminación del último rol: debe rechazarse.
- POST sin CSRF: debe ser rechazado por Spring Security.

---

### Task 1: Servicios de roles y permisos

**Files:**
- Modify: `IRoleService.java`, `IPermissionService.java`, `RoleServiceImpl.java`, `PermissionServiceImpl.java`
- Test: pruebas unitarias existentes y nuevas para CRUD/asociaciones.

- [ ] Completar las operaciones CRUD con nombres `findAll` y `findById` y probar asociaciones.

### Task 2: Controladores y autorización

**Files:**
- Create/modify: `RoleController.java`, `PermissionController.java`

- [ ] Implementar GET/POST para CRUD y asociación/retiro de permisos.

### Task 3: Vistas, estilos y documentación de la parte C

**Files:**
- Create: `src/main/resources/templates/roles/list.html`, `permissions/list.html`, `static/css/app.css`
- Modify: `README.md`, configuración de recursos.

- [ ] Crear vistas de login, registro, usuarios, roles, permisos y asociaciones.
- [ ] Añadir CSS y expresiones Thymeleaf con CSRF.
- [ ] Documentar ejecución, usuarios de prueba, pruebas y WAR.
- [ ] Validar referencias de templates, rutas, dependencias y estado Git.
