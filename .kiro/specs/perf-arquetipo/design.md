# Diseño: arquetipo de pruebas de performance

## Capas
- `core`: infraestructura genérica. `EnvConfig` resuelve propiedades; `LoadProfile` aplica el perfil; `Feeders` crea el CSV data set; `Reports` crea HTML y JTL; `BaseFlowTest` es la plantilla.
- `api`: métodos estáticos que devuelven un `DslHttpSampler` (una petición cada uno) con sus validaciones.
- `flows`: una clase por flujo, que declara los pasos. `AuthenticatedFlowTest` agrega el login como `prelude()`.

## Resolución de configuración
1. `env` = `-Denv` o `local`.
2. Se carga `env/default.properties` (obligatorio) y `env/<env>.properties` (obligatorio; si no existe, error con el ambiente).
3. Se superpone cada clave obligatoria con `-Dclave` si está definida. Se registra qué claves vinieron de `-D` (explícitas).
4. Se valida presencia de todas las claves obligatorias y que `data.file` exista.
5. `LoadProfile.apply`: smoke fija users/ramp/hold salvo los explícitos; stress multiplica users×3 solo si `users` no es explícito.
6. Los números se validan (enteros positivos, p95 y error numéricos).

`EnvConfig.load(Map<String,String> sysProps, ClassLoader/Path)` es puro y testeable: recibe las propiedades de sistema como mapa.

## Plantilla
`BaseFlowTest.run(steps)`: `testPlan(csv, threadGroup().rampToAndHold(users, ramp, hold).children(prelude + steps con think time intercalado), reports)`. Después `assertSla`.
La duración de hold se toma de `hold.seconds`. Think time: `thinkTime(ms)` entre pasos, no después del último.

## Stub
`stub/mappings/*.json` (formato WireMock). Docker: imagen `wiremock/wiremock` con volumen. Embebido: `WireMockLauncherListener` (LauncherSessionListener registrado vía ServiceLoader en `META-INF/services`), que lee el mismo directorio. Para que solo exista en `-Pstub`, el listener y su servicio se compilan/añaden desde un directorio de fuentes del perfil (`src/stub/java`, `src/stub/resources`), y la dependencia WireMock solo está en el perfil.

## Riesgos
- API del DSL: se valida con compilación y un test descartable.
- Docker y embebido comparten el puerto 8089: no usar a la vez.
