---
inclusion: always
---
# Reglas de core
- Core no contiene negocio: sin URLs, endpoints, payloads ni referencias a `api/` o `flows/`.
- Puntos de extensión por método sobrescribible (p. ej. `prelude()`), no por dependencias hacia `api/`.
- Sin "..." ni TODOs en clases de core.
- Los tests unitarios de core no llevan `@Tag`; los flujos llevan `@Tag("perf")`.
- Precedencia de configuración: `-Dclave` > `env/<env>.properties` > `env/default.properties`.
- Un valor explícito por `-D` de users/ramp.seconds/hold.seconds nunca lo modifica el perfil.
- No agregar dependencias sin justificarlas en `docs/decisions/001-estructura-arquetipo.md`.
- No inventar APIs del DSL 2.3: validar con `mvn compile`.
- Sin credenciales reales en el repo.
- `stub/mappings/login.json` y `cart.json` se generan con `java scripts/GenerarMappings.java` desde `data/users.csv`; no se editan a mano. `--check` debe terminar en 0 antes de un PR.
- Al alternar entre `-Pstub` y ejecución sin perfil, usar `mvn clean` (el archivo de servicio del stub queda en `target/`).
- Usar `threadPause` como think time (la DSL 2.3 no tiene `thinkTime`) y `queryLanguage(JSON_PATH)` en `jsonExtractor` con expresiones `$.x`.
