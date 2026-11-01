# Tasks: <Nombre del feature>

| Campo | Valor |
|-------|-------|
| Slug | `<feature>` |
| Plan | [`plan/<feature>.md`](../plan/<feature>.md) |
| Responsable | <Nombre> |
| Rama | `feature/rest-<feature>` |
| Estado | Pendiente |
| Bloqueos externos | <`rest-foundation` T02, ... o "Ninguno"> |

## Progreso

- [ ] T01 — <título>
- [ ] T02 — <título>
- [ ] T03 — <título> [P]
- [ ] T0n — Verificación final

---

## T01 — <título>

**Cubre:** <E1, RN-01, CA-02>
**Depende de:** <— / T0x / feature Tyy>

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IXRepository.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/XServiceImplTest.java`

**Cambios**

- <cambio concreto>
- <cambio concreto>

**Validación**

- `./mvnw clean test` en verde.
- <prueba o verificación específica: "`XServiceImplTest.rechazaRecursoAjeno` pasa">.

**Commit:** `feat(<feature>): <descripción> (<feature> T01)`

---

## T0n — Verificación final

**Cubre:** todo el feature

**Validación**

- [ ] `./mvnw clean verify` en verde; cobertura de los servicios nuevos ≥ 90 % (`target/site/jacoco/index.html`).
- [ ] Carpeta de Postman del feature ejecutada en el Collection Runner sobre una base recién iniciada, sin fallos.
- [ ] (Solo si `rest-docs` ya está en `develop`) Todos los endpoints aparecen documentados en `/finanzas-personales/swagger-ui.html`.
- [ ] El login y las pantallas del MVC siguen funcionando.
- [ ] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [ ] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(<feature>): verify feature (<feature> T0n)` (solo si hubo cambios)
