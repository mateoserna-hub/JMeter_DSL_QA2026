## Qué cambia

<!-- Describe el cambio en 2 o 3 líneas. Indica el flujo o la capa afectada (core, api, flows, stub, docs). -->

## Tipo de cambio

- [ ] Flujo nuevo (`flows/`)
- [ ] Petición nueva (`api/`)
- [ ] Cambio en `core/` (requiere revisión del líder y su suplente)
- [ ] Configuración de ambiente (`env/*.properties`)
- [ ] Stub (`stub/mappings/`, `docker-compose.yml`)
- [ ] Documentación

## Checklist

**Estructura**
- [ ] Un flujo nuevo es una clase en `flows/`; solo se agregaron métodos en `api/` si la petición no existía.
- [ ] Cada petición nueva en `api/` tiene al menos una validación.
- [ ] `core/` no contiene URLs, endpoints, payloads ni referencias a `api/` o `flows/`.
- [ ] Sin "..." ni TODOs en clases de `core/`.
- [ ] Los flujos llevan `@Tag("perf")`; los tests unitarios de core no llevan etiqueta.

**Configuración**
- [ ] Las claves nuevas están en `env/default.properties` o en cada ambiente, y no se editó Java para cambiar URL, usuarios, duración o perfil.
- [ ] Sin credenciales, tokens ni URLs reales en el código, los `.properties` ni los CSV.

**Dependencias**
- [ ] No se agregaron dependencias, o están justificadas en `docs/decisions/001-estructura-arquetipo.md`.

**Verificación**
- [ ] `mvn clean test -DexcludedGroups=perf` pasa (tests unitarios).
- [ ] `mvn clean test -Pstub` pasa y genera `target/reports/<Flujo>/<fecha>/html/index.html`.
- [ ] Si cambió `data/users.csv`: `java scripts/GenerarMappings.java --check` termina en 0 (mappings sincronizados).
- [ ] Adjunto el comando ejecutado y el resumen de la salida (muestras, errores, p95).
- [ ] Si el cambio toca precedencia o perfiles, se actualizaron los tests de `EnvConfigTest` / `LoadProfileTest`.

**Documentación**
- [ ] README actualizado si cambia la forma de ejecutar o de agregar un flujo.
- [ ] Si hay decisión de diseño nueva, se registró una nota en `docs/decisions/`.

## Evidencia

<!-- Pega el comando y la salida resumida. Si corriste contra el stub, indícalo: esas métricas no son línea base de ningún sistema real. -->
