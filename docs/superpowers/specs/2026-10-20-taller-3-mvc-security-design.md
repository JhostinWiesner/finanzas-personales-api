# Taller 3: MVC, autenticación y autorización — Diseño

## Objetivo

Completar exclusivamente la parte C del módulo: gestión de roles y permisos con Spring MVC, Thymeleaf y Spring Security, sin implementar usuarios, registro ni módulos financieros.

## Decisiones

- Los servicios de roles y permisos expondrán `findAll`, `findById`, `create`, `update` y `delete`, conservando compatibilidad con la API existente.
- Las rutas de roles usarán `ROLE_READ` y `ROLE_WRITE`; las de permisos usarán `PERMISSION_READ` y `PERMISSION_WRITE`.
- Los controladores devolverán vistas en GET y `redirect:` en POST. Todos los formularios Thymeleaf usarán `th:action`, conservando CSRF.
- El servicio de roles resolverá asociación y retiro de permisos; las reglas de autenticación y usuarios serán responsabilidad de las otras partes.

## Vistas y flujo

Se crearán vistas de roles y permisos con CSS propio y formularios para CRUD y asociación/retiro. La navegación de autenticación queda fuera de esta parte.

## Pruebas

Se cubrirán con JUnit/Mockito los servicios de roles y permisos, incluyendo validaciones, duplicados, asociaciones y eliminaciones.

## Fuera de alcance

No se implementarán CRUD de finanzas ni despliegue remoto a Tomcat, porque requieren credenciales e infraestructura externa. El WAR y la documentación local quedarán preparados.
