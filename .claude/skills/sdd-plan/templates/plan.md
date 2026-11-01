# Plan: <Nombre del feature>

| Campo | Valor |
|-------|-------|
| Slug | `<feature>` |
| Spec | [`specs/<feature>.md`](../specs/<feature>.md) |
| Responsable | <Nombre> |
| Rama | `feature/rest-<feature>` |
| Estado | Borrador |
| Última actualización | <AAAA-MM-DD> |

## 1. Resumen y trazabilidad

<2–4 líneas del enfoque.>

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | `GET /rest/v1/<recursos>`, `GET /rest/v1/<recursos>/{id}` | `findAll`, `findById` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest/v1`

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `GET /<recursos>` | `hasAuthority('FINANCE_READ')` | — | `List<XResponse>` | 200 | 401, 403 |
| E2 | `GET /<recursos>/{id}` | `hasAuthority('FINANCE_READ')` | — | `XResponse` | 200 | 401, 403, 404 |
| E3 | `POST /<recursos>` | `hasAuthority('FINANCE_WRITE')` | `XRequest` | `XResponse` | 201 + `Location` | 400, 401, 403, 404, 409 |
| E4 | `PUT /<recursos>/{id}` | `hasAuthority('FINANCE_WRITE')` | `XRequest` | `XResponse` | 200 | 400, 401, 403, 404, 409 |
| E5 | `DELETE /<recursos>/{id}` | `hasAuthority('FINANCE_WRITE')` | — | — | 204 | 401, 403, 404, 409 |

Ejemplo de request y response de E3:

```json
{ }
```

## 3. DTOs (`dto/request`, `dto/response`)

```java
public record XRequest(
        @NotBlank(message = "El nombre es obligatorio.") @Size(max = 100) String name,
        @NotNull(message = "...") @Positive(message = "...") @Digits(integer = 12, fraction = 2) BigDecimal amount
) {}

public record XResponse(Long id, String name, BigDecimal amount) {}
```

## 4. Mappers (`mapper`)

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `XMapper` | `entityToDto` | `category.id → categoryId`, `category.name → categoryName` |
| | `dtoToEntity` | ignora `id`, `accessAccount`, relaciones y colecciones |
| | `updateEntityFromDto` | igual que `dtoToEntity` |

## 5. Repositorios

```java
Optional<X> findByIdAndAccessAccountId(Long id, Long accessAccountId);

@Query("""
        SELECT COALESCE(SUM(...), 0) FROM X x WHERE ...
        """)
BigDecimal sumSomething(...);
```

## 6. Servicios

```java
public interface IXService {
    List<X> findAll(Long accessAccountId);
    X findById(Long accessAccountId, Long id);
    X create(Long accessAccountId, X x, Long relatedId);
    X update(Long accessAccountId, Long id, X changes, Long relatedId);
    void delete(Long accessAccountId, Long id);
}
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `create` | RN-01, RN-02 | Relacionado ajeno o inexistente → `EntityNotFoundException`; <...> → `ValidationException` | `@Transactional` |

## 7. Seguridad y configuración

<Cambios en `WebSecurityConfig`, propiedades, `OpenApiConfig`... o "Ninguno".>

## 8. Estrategia de pruebas

**`XServiceImplTest`** (`src/test/java/com/icesi/mocks/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `create` con datos válidos guarda y retorna | CA-03 | entidad guardada con propietario |
| `findById` de un recurso de otro usuario | RN-01 | `EntityNotFoundException` |

Otras pruebas (mappers, MockMvc) si aplican.

## 9. Datos falsos

**Fixtures de prueba:** <builders o métodos `buildX()` reutilizables y sus valores>.

**`data.sql` (dev), agregado al final:**

```sql
-- <feature>
INSERT INTO ...;
```

## 10. Postman (carpeta `<NN> <Nombre>`)

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 1 | `POST {{baseUrl}}/<recursos>` | usa `token`; guarda `xId` | 201, `id` presente |
| 2 | `GET {{baseUrl}}/<recursos>/{{xId}}` | — | 200, campos iguales |
| n | `GET .../{{xId}}` sin token | — | 401 |
| n | `GET .../{{xIdOtroUsuario}}` | — | 404 |

## 11. Riesgos y decisiones

- <Decisión> — <alternativa descartada y por qué>.
