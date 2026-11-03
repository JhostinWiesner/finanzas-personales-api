# Reglas del Proyecto (Constitution)

- **Patrón:** MVC con Controllers, Services, Repositories y Entities.
- **Seguridad:** BCrypt para hashing de contraseñas. CSRF obligatorio (`th:action`).
- **Navegación:** Retornar String con plantilla en `GET`. Redireccionar (`redirect:`) en `POST`.
- **UI:** Incluir CSS en todas las vistas (Bootstrap/Tailwind).
- **Pruebas:** Cobertura de tests unitarios/integración con JUnit 5 para el 100% de los `@Service`.