# Arquetipo de pruebas de performance con JMeter DSL (v0)

## Qué cambia

Proyecto Maven inicial (Java 17, JUnit 5, `jmeter-java-dsl` 2.3, paquete `com.equipo.perf`) para que varios equipos escriban pruebas de performance cambiando solo configuración y agregando clases pequeñas.

- `core/`: `EnvConfig` y `LoadProfile` (configuración por ambiente y perfiles), `BaseFlowTest` (plantilla con validación de SLA), `Reports`, `Feeders`.
- `api/`: `AuthApi`, `CartApi`, `CheckoutApi`, `OrdersApi`.
- `flows/`: `CheckoutFlowTest`, `OrderHistoryFlowTest`, `support/AuthenticatedFlowTest` y la prueba negativa `AssertionFailureFlowTest` (`@Tag("negativo")`: espera el fallo del SLA, build verde).
- `verificacion/CsvDistributionTest`: comprueba reciclado, compartición y fin de datos del CSV leyendo el journal de WireMock.
- Exportación opcional del plan a JMX con `-Djmx.export=true` (`plan.jmx` junto al reporte; sin la bandera no cambia nada). Verificado ejecutándolo con JMeter 5.6.3. Cambio en `core/` pendiente de revisión.
- `data/users.csv` con **20 filas** ficticias (cubre `stress` en `local`, `qa` y `stg`) y advertencia en el log, sin fallar, cuando los hilos superan las filas del CSV (`Feeders.rowWarning`; ver "Pendiente antes de aprobar").
- Stub WireMock en el puerto 8089 con los mismos `stub/mappings/` para `docker compose up -d` y `mvn test -Pstub`. Valida credenciales y SKU contra `data/users.csv`. `login.json` y `cart.json` se generan con `java scripts/GenerarMappings.java` (`--check` detecta desincronización).
- Documentación: README v0, Nota 001, ficha JMeter DSL v0.5 y evidencias.

## Tipo de cambio

- [x] Flujo nuevo (`flows/`)
- [x] Petición nueva (`api/`)
- [x] Cambio en `core/` (requiere revisión del líder y su suplente)
- [x] Configuración de ambiente (`env/*.properties`)
- [x] Stub (`stub/mappings/`, `docker-compose.yml`)
- [x] Documentación

## Checklist

**Estructura**
- [x] Un flujo nuevo es una clase en `flows/`; solo se agregaron métodos en `api/` si la petición no existía.
- [x] Cada petición nueva en `api/` tiene al menos una validación.
- [x] `core/` no contiene URLs, endpoints, payloads ni referencias a `api/` o `flows/`. (Las URLs que aparecen en `core/` están solo en datos de los tests unitarios.)
- [x] Sin "..." ni TODOs en clases de `core/`. (El único `...` es el varargs `ThreadGroupChild... steps` que pide el diseño.)
- [x] Los flujos llevan `@Tag("perf")`; los tests unitarios de core no llevan etiqueta.

**Configuración**
- [x] Las claves nuevas están en `env/default.properties` o en cada ambiente, y no se editó Java para cambiar URL, usuarios, duración o perfil.
- [x] Sin credenciales, tokens ni URLs reales en el código, los `.properties` ni los CSV. (Datos ficticios; `*.example.com` son marcadores.)

**Dependencias**
- [x] Las dependencias están justificadas en `docs/decisions/001-estructura-arquetipo.md`.

**Verificación**
- [x] `mvn clean test -DexcludedGroups=perf` pasa (46 tests unitarios).
- [x] `mvn clean test -Pstub` pasa (56 tests: 46 unitarios, 3 flujos y 7 de verificación) y genera `target/reports/<Flujo>/<fecha>/html/index.html`.
- [x] Comandos y resúmenes de salida adjuntos en `docs/evidence/`.
- [x] `java scripts/GenerarMappings.java --check` termina en 0 (mappings sincronizados con `users.csv`).
- [x] Cambios de precedencia y perfiles cubiertos en `EnvConfigTest` / `LoadProfileTest`; advertencia de filas cubierta en `FeedersTest`.

**Documentación**
- [x] README actualizado.
- [x] Decisión de diseño registrada en `docs/decisions/001-estructura-arquetipo.md`.

## Evidencia

Todas las corridas son contra el stub WireMock (embebido o en Docker). **Esas métricas no son línea base de ningún sistema real.**

| Qué | Comando | Resultado |
|---|---|---|
| Suite completa | `mvn clean test -Pstub` | 56 tests, BUILD SUCCESS; flujos con 0 errores ([06](../evidence/06-clean-test-stub-final.md)) |
| Exportación a JMX | `-Djmx.export=true` y JMeter 5.6.3 en línea de comandos | `plan.jmx` junto al reporte; 33 muestras y 0 errores al ejecutarlo en JMeter. Sin la bandera no se genera ([10](../evidence/10-exportacion-jmx.md)) |
| Hilos frente a filas | `-Dusers=25` y `stg` + `stress` | 25 sobre 20 filas: advertencia con ambos valores y build verde; 15 sobre 20: sin advertencia ([08](../evidence/08-reparto-csv.md)) |
| `qa` con `-Dbase.url` | `mvn test -Pstub -Denv=qa -Dbase.url=http://localhost:8089` | 3 usuarios, 0 errores ([01](../evidence/01-qa-load-url-override.md)) |
| `stg` stress | `mvn test -Pstub -Denv=stg -Dprofile=stress -Dbase.url=...` | 15 usuarios (5 × 3), 0 errores ([02](../evidence/02-stg-stress.md)) |
| `-D` explícitos | `mvn test -Pstub -Denv=qa -Dusers=5 -Dhold.seconds=60 -Dbase.url=...` | 5 usuarios, hold 60 s ([03](../evidence/03-qa-users-hold-explicitos.md)) |
| CSV llega sin literales | CheckoutFlowTest con CSV real y con CSV de control | 0 errores vs 100 % de errores y SLA roto ([04](../evidence/04-csv-llega-al-stub.md)) |
| Aserción fallida (esperada) | `-Dgroups=negativo` | 7 de 15 muestras con error, SLA falla y el test lo espera: verde. Con `-Dsla.error.pct=100` se pone rojo ([05](../evidence/05-asercion-fallida.md)) |
| Reparto del CSV | `-Dgroups=verificacion` | Recicla al terminar el archivo; cursor compartido entre hilos; `THREAD` da un cursor por hilo; `stopThreadOnEOF` detiene el hilo ([08](../evidence/08-reparto-csv.md)) |
| Docker | `docker compose up -d` + flujo + `CsvDistributionTest` | contenedor `healthy`, mappings con validación, 0 errores, verificación del CSV verde ([07](../evidence/07-docker-compose.md)) |
| Login por iteración | experimento con `onceOnlyController` | 48 logins por 45 checkouts hoy; 3 logins con una vez por hilo ([09](../evidence/09-login-por-iteracion.md)) |

## Hallazgos a tener en cuenta

- En la DSL 2.3 `jsonExtractor` usa JMESPath por defecto; se fuerza `JSON_PATH` para `$.token`.
- No existe `thinkTime`; se usa `threadPause`.
- `htmlReporter(dir)` crea una subcarpeta; se usa la forma `(dir, nombre)`.
- Al alternar entre `-Pstub` y ejecución sin perfil hay que usar `mvn clean`.
- `AuthenticatedFlowTest` es una desviación de la estructura original (ver Nota 001).

## Pendiente antes de aprobar

- [ ] Revisión del líder del arquetipo y de su suplente (cambios en `core/`).
- [ ] Reemplazar `qa.example.com` y `stg.example.com` por las URLs reales de cada equipo.
- [ ] Ver la ficha v0.5, sección "Pendientes para v1" (`Sharing.THREAD_GROUP`, `randomOrder()`, otros extractores).
- [ ] **Decisión pendiente (Nota 001):** login por iteración (hoy) o una vez por hilo. Hay una propuesta de clave `login.mode`, sin implementar.
- [ ] **Cambios en `core/` sin revisar** (registrados en la Nota 001; requieren al líder y su suplente):
  - Advertencia de hilos frente a filas (`Feeders.rowWarning`, `FeedersTest`, `UsersCsvTest`).
  - Exportación opcional a JMX (`BaseFlowTest.buildPlan`/`exportJmx`, `Reports.jmxFile`, `JmxExportTest`, `JmxExportFlowTest`). Cambia la estructura de `run`: el plan se arma en un método. Sin la bandera el plan que se ejecuta es el mismo.
- [ ] **JMX:** la apertura en la interfaz gráfica de JMeter no está verificada, y el JMX exportado no lleva listeners de reporte (`htmlReporter` impide que JMeter lo abra).
- [ ] **Usuarios repetidos en un sistema real:** el CSV de 20 filas cubre `stress` en los tres ambientes, pero con `-Dusers` mayor que 20 un mismo usuario queda en varios hilos. Confirmar si el sistema real lo admite (README, "Datos de prueba").
- [ ] Las evidencias 01 a 04, 07 y 09 se tomaron con el CSV de 5 filas; no dependen de su tamaño y no se repitieron.
