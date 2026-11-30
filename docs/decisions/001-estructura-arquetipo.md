# Nota 001: Estructura del arquetipo de performance

- Estado: aceptada
- Alcance: todo el repositorio `perf-arquetipo`

## Contexto

Varios equipos necesitan pruebas de performance con la misma forma: mismos reportes, mismo criterio de SLA y misma manera de configurar ambientes. Hoy cada equipo arma su propio script, y cambiar de ambiente o de carga obliga a editar código o un archivo `.jmx`.

## Decisión

Un único proyecto Maven (Java 17, JUnit 5, `jmeter-java-dsl` 2.3, paquete `com.equipo.perf`) organizado en tres capas bajo `src/test/java`:

| Capa | Contenido | Regla |
|---|---|---|
| `core/` | `EnvConfig`, `LoadProfile`, `BaseFlowTest`, `Reports`, `Feeders` | Sin negocio: sin URLs, endpoints ni payloads. No conoce `api/` ni `flows/`. |
| `api/` | `AuthApi`, `CartApi`, `CheckoutApi`, `OrdersApi` | Un método = una petición, con al menos una validación. |
| `flows/` | Un `*FlowTest` por flujo, más `flows/support/` | Declaran pasos; no duplican login, URLs ni configuración. |

Configuración por ambiente en `src/test/resources/env/{default,local,qa,stg}.properties`, con precedencia `-Dclave` > `env/<env>.properties` > `env/default.properties` y ambiente por defecto `local`.

## Por qué

- **Core separado.** Concentra lo que no cambia entre equipos (configuración, perfiles, SLA, reportes). Un equipo nuevo solo escribe `api/` y `flows/`. Al no tener negocio, se puede revisar y versionar aparte.
- **Precedencia `-D`.** Permite cambiar URL, usuarios, duración y perfil desde la línea de comandos o el pipeline, sin editar Java. Un valor explícito por `-D` se usa tal cual con cualquier perfil: el perfil `stress` solo multiplica (×3) los usuarios que vienen de archivo, y `smoke` solo reemplaza lo que vino de archivo. Así quien fija un número a mano obtiene ese número.
- **Patrón plantilla (`BaseFlowTest`).** Un flujo se reduce a llamar `run(pasos...)`. La plantilla arma el plan, aplica think time entre pasos (no tras el último), escribe reportes y valida el SLA sobre `stats.overall()`. Como el flujo no puede saltarse la validación, el criterio de SLA es igual en todos los equipos.
- **Revisión de la plantilla.** Cualquier cambio en `core/` requiere la aprobación del líder técnico del arquetipo y de su suplente. Los cambios en `api/` y `flows/` los revisa el equipo dueño del flujo. La revisión doble protege la parte que todos comparten.
- **Código y no JMX.** El plan vive en Java: se versiona, se revisa en un PR, se refactoriza con el IDE y se ejecuta con `mvn test`.

## Alternativas descartadas

1. **Archivos JMX planos por equipo.** Son XML difícil de revisar en un PR, duplican login y configuración en cada archivo, no se reutilizan entre flujos y obligan a editar el archivo para cambiar de ambiente.
2. **Módulo único sin separar `core/`, `api/` y `flows/`.** Es más simple al inicio, pero mezcla infraestructura con negocio. Cada equipo terminaría modificando las mismas clases y el SLA o la configuración podrían divergir entre equipos.

## Desviación respecto de la estructura original: `AuthenticatedFlowTest`

La estructura original no tenía `flows/support/AuthenticatedFlowTest`. Se agregó porque `BaseFlowTest` (en `core/`) no puede llamar a `AuthApi.login()` sin conocer `api/`, lo que rompería la regla de que core no tiene negocio. Sin esta clase, cada flujo con sesión repetiría el login.

- `BaseFlowTest.prelude()` devuelve una lista vacía y es el punto de extensión.
- `AuthenticatedFlowTest` (abstracta, en `flows/support/`) sobrescribe `prelude()` con `AuthApi.login()`.
- `CheckoutFlowTest` y `OrderHistoryFlowTest` la extienden. `OrderHistoryFlowTest` reutiliza `AuthApi` por herencia, sin duplicarlo.
- Un flujo sin autenticación extiende `BaseFlowTest` directamente.

## Dependencias y justificación

| Dependencia | Alcance | Justificación |
|---|---|---|
| `us.abstracta.jmeter:jmeter-java-dsl:2.3` | test | Motor de carga y DSL. Versión fijada por decisión de diseño. |
| `org.junit.jupiter:junit-jupiter:5.10.2` | test | Ejecuta flujos y tests unitarios; permite `@Tag("perf")` y `-DexcludedGroups=perf`. |
| `org.wiremock:wiremock-standalone:3.9.1` | solo perfil `stub` | Stub embebido para `mvn test -Pstub`. Se usa la variante standalone porque empaqueta Jetty y Jackson con otro paquete, lo que evita conflictos con las librerías de JMeter. |
| `org.junit.platform:junit-platform-launcher:1.10.2` | solo perfil `stub` | Provee la interfaz `LauncherSessionListener` que usa el listener del stub. Alineada con JUnit 5.10.2. |
| `maven-compiler-plugin:3.13.0`, `maven-surefire-plugin:3.2.5` | build | Versiones fijadas para builds reproducibles. Surefire propaga `-D` al JVM del test (verificado). |

No se agregó ninguna otra dependencia (ni Lombok, ni librerías de logging, ni de aserciones).

## Consecuencias

- Los equipos nuevos no necesitan tocar `core/`; si lo necesitan, abren un PR que revisan el líder y su suplente.
- Los mensajes de error de configuración nombran la clave o ruta y el ambiente, y fallan antes de arrancar la carga.
- El código del stub embebido y su registro de servicio se excluyen de la compilación salvo con `-Pstub`. Efecto: al alternar entre `-Pstub` y ejecución sin perfil hay que usar `mvn clean`, porque un archivo de servicio viejo en `target/` provoca `ServiceConfigurationError`.
- `stub/mappings/login.json` y `cart.json` se generan desde `data/users.csv` con `scripts/GenerarMappings.java` (JDK en modo de archivo fuente único, sin dependencias nuevas). `--check` detecta desincronización.
- El stub por Docker y el embebido usan el mismo puerto (8089) y los mismos `stub/mappings/`; no se usan a la vez.
- Las métricas contra el stub no representan ningún sistema real.
- `jsonExtractor` en la DSL 2.3 usa JMESPath por defecto; el arquetipo fuerza JSONPath con `queryLanguage(JSON_PATH)` para respetar la expresión `$.token`.

## Cambios en `core/` pendientes de revisión

Según esta nota, todo cambio en `core/` requiere la aprobación del líder técnico del arquetipo y de su suplente. Hasta que la den, estos cambios están hechos pero **sin revisar**:

| Cambio | Archivos | Qué hace |
|---|---|---|
| Exportación opcional del plan a JMX (`-Djmx.export=true`) | `core/BaseFlowTest.java` (`buildPlan`, `exportJmx`, `jmxRequested`, `jmxWarning`; el plan se arma en un método en lugar de en línea), `core/Reports.java` (`jmxFile`), tests `JmxExportTest` y `verificacion/JmxExportFlowTest` | Con la bandera guarda `plan.jmx` en `target/reports/<Flujo>/<fecha>/`. El JMX se arma **sin** los listeners de reporte porque `htmlReporter` es una clase de la DSL que JMeter no conoce. Sin la bandera el plan que se ejecuta es el mismo y no se escribe nada. No agrega dependencias ni claves de `env/*.properties` |
| Advertencia de hilos frente a filas del CSV | `core/Feeders.java` (`rowWarning`, `countRows`), `core/BaseFlowTest.java` (una línea en `run`), tests `FeedersTest` y `UsersCsvTest` | Si los hilos resueltos superan las filas de datos de `data.file`, imprime `[perf] ADVERTENCIA: hay más hilos que filas en el CSV: hilos=N, filas=M (...)`. No hace fallar la corrida; si el CSV no se puede leer, no avisa. No agrega claves ni dependencias |

## Decisión pendiente: login por iteración o una vez por hilo

**Estado: pendiente de decisión. No está implementado.** Hoy el arquetipo hace login en cada iteración.

### Qué pasa hoy (confirmado)

`AuthenticatedFlowTest.prelude()` devuelve `AuthApi.login()`, y `BaseFlowTest.run` lo pone como primer hijo del thread group. El thread group repite todos sus hijos hasta que termina el hold, así que **el login se ejecuta en cada iteración**. Datos medidos contra el stub (evidencias [08](../evidence/08-reparto-csv.md) y [09](../evidence/09-login-por-iteracion.md)):

- 12 iteraciones de un hilo dieron 12 logins.
- 3 hilos durante 15 s dieron 48 logins, 46 `AddToCart` y 45 `Checkout`.
- Cada iteración lee una fila nueva del CSV y obtiene un token nuevo.
- Con el flujo de checkout, 1 de cada 3 peticiones es un login.

### Opciones

| | A. Login por iteración (hoy) | B. Login una vez por hilo |
|---|---|---|
| Qué simula | Visitas cortas: entrar, comprar y salir | Usuarios con sesión larga que repiten operaciones |
| Cómo se logra | Es el comportamiento actual | `onceOnlyController(...)` de la DSL 2.3 alrededor del login. Con 3 hilos hizo exactamente 3 logins |
| Peticiones de negocio por segundo | Base (2,80 iteraciones/s con 3 hilos contra el stub) | Más: 5,43 iteraciones/s (+94 %) si la pausa va dentro del controller |
| Peticiones totales por segundo | Base (8,65 req/s) | 11,24 req/s (+30 %) con la pausa dentro; **5,87 req/s (−32 %) si la pausa queda fuera** |
| Carga sobre el servicio de autenticación | Alta y constante | Solo al subir la rampa |
| Token | Siempre fresco | Dura todo el hold: si expira antes, el resto de la corrida da 401 y rompe el SLA de error |
| Fila del CSV | Una por iteración, coherente con el token de esa iteración | Se deduce de la evidencia 08 (una fila por iteración) que se seguiría leyendo una fila nueva en cada iteración: el token quedaría atado al usuario de la primera fila, pero `SKU` (y `USER`) cambiarían. No se midió en el plan B |

Las cifras son del stub, que responde en ~1 ms: el tiempo de iteración lo marca la pausa de 500 ms, por lo que **no sirven como pronóstico de un sistema real**. El orden de magnitud depende de la latencia real del login y de `think.time.ms`.

### Propuesta de configuración (sin implementar)

- Clave opcional `login.mode` con valores `per-iteration` (por defecto, comportamiento actual) y `once-per-thread`. Se resuelve con la misma precedencia (`-D` > ambiente > default) y un valor desconocido falla antes de la carga listando los válidos.
- `AuthenticatedFlowTest.prelude()` devolvería el login directo o `onceOnlyController(login, pausa)` según la clave. Quien no use la clave no ve cambios.
- Leer la clave obliga a ampliar `EnvConfig`, que está en `core/`: el cambio requiere la revisión del líder y su suplente y tests de precedencia y de valor inválido.
- Con `once-per-thread`, la pausa debe ir dentro del controller; si no, el flujo queda más lento que hoy (caso B2 de la evidencia 09).

### Qué hace falta para decidir

1. Vigencia (TTL) real del token y qué responde el sistema cuando expira.
2. Si el objetivo es medir carga de negocio con sesiones largas o también el costo de autenticarse.
3. Latencia real del login frente a las demás peticiones.
4. Si el mismo usuario puede tener varias sesiones simultáneas (también afecta al CSV; ver README).

Mientras no se decida, el arquetipo conserva el login por iteración.
