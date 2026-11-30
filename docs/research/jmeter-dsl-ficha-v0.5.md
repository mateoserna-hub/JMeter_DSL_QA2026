# Ficha: JMeter DSL (jmeter-java-dsl) v0.5

Secciones 1 a 4. Versión evaluada: `us.abstracta.jmeter:jmeter-java-dsl:2.3`.

## Cómo leer esta ficha

- **[Verificado]**: lo comprobé ejecutando código en este repositorio (compilación, corrida contra el stub o test unitario).
- **[Por verificar]**: viene de lectura de firmas (`javap`), de la documentación del proyecto o de lo esperado, y no lo ejecuté aquí.

Entorno de verificación: macOS, JDK Temurin 21.0.11 compilando con `--release 17`, Maven 3.9.9, JUnit 5.10.2, WireMock 3.9.1 (embebido en `localhost:8089` y en Docker con `wiremock/wiremock:3.9.1`). Todas las corridas fueron contra el stub, por lo que **ninguna métrica de esta ficha es línea base de un sistema real**. Evidencias en `docs/evidence/`.

Historial: v0.5 inicial; revisión posterior con CSV en el cuerpo, aserción fallida, Docker, reparto de filas del CSV, login por iteración y exportación a JMX verificados.

## Hallazgos clave de la DSL 2.3

1. `jsonExtractor` interpreta la expresión como **JMESPath** por defecto; `$.token` (JSONPath) falla. Se corrige con `.queryLanguage(JsonQueryLanguage.JSON_PATH)`. [Verificado]
2. No existe `thinkTime`; la pausa se hace con `threadPause(Duration)`. [Verificado]
3. `htmlReporter(directorio)` crea una **subcarpeta** con fecha y UUID; `htmlReporter(directorio, nombre)` deja `directorio/nombre/index.html`. [Verificado]
4. Una correlación rota no se nota sola: la petición siguiente envía el literal `${TOKEN}`. Hay que validar la respuesta o hacer que el servidor rechace el literal. [Verificado]
5. Una aserción que no se cumple marca la muestra como error aunque el HTTP sea 200. [Verificado]
6. Un plan exportado con `saveAsJmx` que incluya `htmlReporter` no abre en JMeter: la clase del listener es de la DSL. Sin ese listener sí abre y corre en JMeter 5.6.3. [Verificado]

---

## 1. Cómo genera la carga

| Tema | Hallazgo | Estado |
|---|---|---|
| Motor | La DSL trae Apache JMeter como dependencia y ejecuta el plan dentro del mismo JVM del test: `testPlan(...).run()` devuelve `TestPlanStats`. No hace falta instalar JMeter. | [Verificado] |
| Hilos y rampa | `threadGroup().rampToAndHold(int, Duration, Duration)` sube hasta N hilos durante la rampa y los sostiene durante el hold. Existe también la sobrecarga `(String, String, String)`. | [Verificado] la firma `(int, Duration, Duration)`; [Por verificar] la de `String` |
| Iteraciones | Dentro del hold, cada hilo repite sus pasos en bucle. Ejemplo: 3 usuarios, rampa 5 s y hold 30 s dieron 391 muestras. | [Verificado] |
| Pausas (think time) | La API 2.3 **no tiene `thinkTime`**. El equivalente es `threadPause(Duration)`. En el JTL, dos muestras consecutivas de un hilo quedaron separadas ~509 ms con una pausa de 500 ms. | [Verificado] |
| URL base | `httpDefaults().url(base)` permite usar rutas relativas en `httpSampler("Etiqueta", "/ruta")`. | [Verificado] |
| Timeouts | `httpDefaults().connectionTimeout(Duration)` y `.responseTimeout(Duration)`. Con el puerto cerrado la corrida terminó con 100 % de error en 3 s, sin colgarse. | [Verificado] |
| Orden de ejecución | Los hijos del thread group se ejecutan en el orden declarado. | [Verificado] |
| Iteraciones y login | Todos los hijos del thread group se repiten en cada iteración, el login incluido: con 3 hilos y 15 s hubo 48 `Login`, 46 `AddToCart` y 45 `Checkout`. `onceOnlyController(...)` ejecuta sus hijos una vez por hilo: 3 logins con 3 hilos. Contra el stub, ese cambio dio +30 % de peticiones totales si la pausa va dentro del controller y −32 % si va fuera (evidencia 09; no extrapolar a un sistema real). | [Verificado] |
| Cliente HTTP por defecto | `clientImpl(...)` permite elegir implementación. Cuál es la predeterminada y cómo cambia el rendimiento no se midió. | [Por verificar] |
| Ejecución distribuida o en la nube (BlazeMeter, Azure, OctoPerf) | Existen módulos separados en la documentación; no se usaron. | [Por verificar] |
| Perfiles de carga más complejos (`rampTo`, `holdFor`, `threadGroup` con etapas) | Existen en la API; no se usaron. | [Por verificar] |
| Stub en Docker | `docker compose up -d` con `wiremock/wiremock:3.9.1` y `./stub` montado en solo lectura quedó `healthy` en pocos segundos. Con los mappings regenerados respondieron igual que en la modalidad embebida (login válido 200, par cruzado 401, SKU inválido 400). El flujo corrió con 0 errores y `CsvDistributionTest` también pasó contra el contenedor, porque el journal está en `/__admin/requests` (evidencia 07). Con el contenedor arriba, `-Pstub` falla con mensaje claro. | [Verificado] |
| Capacidad de generación (usuarios por máquina) | No se midió: el stub responde en ~1 ms y las cargas son de 2 a 15 usuarios. | [Por verificar] |

## 2. Cómo se escribe y parametriza

| Tema | Hallazgo | Estado |
|---|---|---|
| Estilo | Java fluido con `import static us.abstracta.jmeter.javadsl.JmeterDsl.*`; el plan se ejecuta desde un test JUnit 5. | [Verificado] |
| Una petición | `httpSampler(etiqueta, ruta)` más `.post(cuerpo, ContentType)` o `.method(...)`, `.header(nombre, valor)` y `.children(...)` para extractores y aserciones. `DslHttpSampler` se puede construir directamente con `new DslHttpSampler(etiqueta, ruta)`. | [Verificado] |
| Variables en cuerpo y encabezados | `${TOKEN}` en un encabezado se resuelve con el valor extraído; el stub rechaza el literal `Bearer ${TOKEN}` (401) y acepta el token real (200). `${USER}`, `${PASS}` y `${SKU}` en el cuerpo JSON también se resuelven: el stub solo acepta pares del CSV y SKU del CSV, y la corrida dio 0 errores en 76 muestras (evidencia 04). | [Verificado] |
| Datos desde CSV | `csvDataSet(String ruta)`: la primera línea (`USER,PASS,SKU`) se usa como nombres de variable y los valores de cada fila llegan al cuerpo de las peticiones. Control negativo: con un CSV de usuarios desconocidos, 76 de 76 muestras fallan con 401 y el SLA se rompe. | [Verificado] |
| CSV: reciclado | Con 5 filas, 1 hilo y 12 iteraciones, el stub recibió `usuario01..05, 01..05, 01, 02`. Al terminar el archivo vuelve a la primera fila; por defecto el hilo no se detiene. Las columnas `USER`, `PASS` y `SKU` de una iteración salen de la misma fila. Medido en el journal de WireMock (`CsvDistributionTest`, evidencia 08). | [Verificado] |
| CSV: compartición por defecto | Con 3 hilos × 2 iteraciones sobre 5 filas llegaron `usuario01`×2 y `usuario02..05`×1: los hilos comparten un único cursor y ninguna fila se repite antes de agotar el archivo. Equivale a `Sharing.ALL_THREADS`. | [Verificado] |
| CSV: `sharedIn(Sharing.THREAD)` | Con 3 hilos × 2 iteraciones llegaron `usuario01`×3 y `usuario02`×3: cada hilo recorre el archivo desde la primera fila con su propio cursor. | [Verificado] |
| CSV: fin de datos | `stopThreadOnEOF()` con 3 filas, 1 hilo y 10 iteraciones: llegaron exactamente 3 `login` y 3 `cart` (`usuario01..03`), sin errores. El hilo se detiene al agotar el archivo; no se envían peticiones con la variable sin resolver. | [Verificado] |
| CSV: hilos frente a filas | Con 15 hilos × 1 iteración sobre las 20 filas del CSV, el stub recibió 15 usuarios distintos (caso `stress` de `stg`). Con 25 hilos sobre 20 filas la corrida terminó con 0 errores y el arranque avisó con `hilos=25, filas=20` (evidencia 08). | [Verificado] |
| CSV: mismo usuario en varios hilos contra un sistema real | Se deduce del cursor compartido que, con más hilos que filas, un mismo usuario queda activo en varios hilos a la vez. El stub no guarda estado, así que no se pudo medir el efecto en un sistema real. | [Por verificar] |
| CSV: `Sharing.THREAD_GROUP`, `randomOrder()`, `ignoreFirstLine()`, `csvDataSet(TestResource)` | Existen en la API (`javap`). `THREAD_GROUP` solo se distingue de `ALL_THREADS` con varios thread groups; no se probó. | [Por verificar] |
| Opciones del CSV | `delimiter`, `variableNames`, `ignoreFirstLine`, `stopThreadOnEOF`, `sharedIn`, `randomOrder`. | [Por verificar] (solo vistas por `javap`) |
| Parametrización por ambiente | La DSL no define un mecanismo propio. Aquí se resuelve en `EnvConfig` (propiedades de archivo y `-D`). | [Verificado] |
| Propagación de `-D` | Surefire 3.2.5 pasa al JVM del test las propiedades `-D` dadas a Maven. Probado con un test que falló cuando la propiedad no llegó. | [Verificado] |
| Compilación | La DSL 2.3 compila con `--release 17`. | [Verificado] |
| Exportar un plan a JMX: `DslTestPlan.saveAsJmx(String)` | Genera el archivo. Con el plan de carga sin listeners de reporte (CSV, valores por defecto HTTP, thread group con 3 peticiones, extractor, aserciones y pausas) pesó 11 582 bytes y `xmllint --noout` lo dio por bien formado. Cabecera `jmeter="5.6.3"`. Usado desde `BaseFlowTest` con `-Djmx.export=true` (evidencia 10). | [Verificado] |
| Releer un JMX en la DSL: `DslTestPlan.fromJmx(String)` | Lee de vuelta el archivo exportado sin error (`JmxExportTest`). **No prueba que JMeter lo abra**: la DSL tiene sus propias clases en el classpath. | [Verificado] |
| **`htmlReporter` dentro del JMX** | El JMX exportado con `htmlReporter` **no abre en JMeter 5.6.3**: `CannotResolveClassException: us.abstracta.jmeter.javadsl.core.listeners.HtmlReporter$AutoFlushingResultCollector` (`rc=1`). La clase es propia de la DSL. Un JMX exportado para JMeter debe armarse sin ese listener. | [Verificado] |
| Ejecutar el JMX sin listeners en JMeter | `jmeter -n -t plan.jmx -l cli.jtl` con JMeter 5.6.3 terminó con `rc=0`: 33 muestras, 0 errores (12 `Login` 200, 11 `AddToCart` 200, 10 `Checkout` 201). Como el stub solo acepta valores del CSV y un token real, el CSV Data Set, el extractor `$.token`, las aserciones y las pausas funcionan fuera de la DSL. El JMX no depende de clases `us.abstracta`. | [Verificado] |
| `jtlWriter` dentro del JMX | La primera exportación tenía `htmlReporter` y `jtlWriter` a la vez y falló al cargar; no se probó el JMX con `jtlWriter` solo, así que no se sabe si ese listener es portable. | [Por verificar] |
| Abrir el JMX en la interfaz gráfica de JMeter | Solo se ejecutó por línea de comandos (`-n`). | [Por verificar] |
| Importar con `JmxFile` / convertir JMX a DSL (`jmx2dsl`) | Existe en la documentación; no se usó. | [Por verificar] |
| Otros protocolos (JDBC, gRPC, JMS, etc.) | Hay módulos adicionales; no se usaron. | [Por verificar] |

## 3. Cómo correlaciona y valida

| Tema | Hallazgo | Estado |
|---|---|---|
| Extractor JSON | `jsonExtractor(variable, expresión)` guarda el valor en una variable JMeter. | [Verificado] |
| **Lenguaje de consulta por defecto** | En 2.3 la expresión se interpreta como **JMESPath**. `"$.token"` es sintaxis JSONPath y falla con `Unable to compile expression "$.token"`. Se corrige con `.queryLanguage(JsonQueryLanguage.JSON_PATH)` (el enum tiene `JMES_PATH` y `JSON_PATH`). | [Verificado] |
| Fallo del extractor | Cuando la expresión no compila, la muestra se marca como error (130 de 262 muestras fallidas en la corrida con el defecto). | [Verificado] |
| Extractor sin coincidencia | Sin `defaultValue`, la variable queda sin definir y la petición siguiente envía el literal `${TOKEN}`. En la corrida con el extractor roto, las peticiones con ese literal no fallaron (el stub las aceptó), así que **la correlación rota no se detecta sola**: hay que validar el token o hacer que el servidor rechace el literal. | [Verificado] |
| Aserción por código | `responseAssertion().fieldToTest(TargetField.RESPONSE_CODE).equalsToStrings("200")` funcionó para 200 y 201. | [Verificado] |
| Aserción por contenido | `responseAssertion().containsSubstrings("\"token\"")` y `("\"orders\"")` pasaron. | [Verificado] |
| Una aserción que falla cuenta como error en `TestPlanStats` | `containsSubstrings("VALOR_QUE_NO_EXISTE")` sobre una respuesta 200 dejó la muestra con `success=false` y `failureMessage` `Test failed: text expected to contain /VALOR_QUE_NO_EXISTE/`. `stats.overall().errorsCount()` contó 7 de 15 muestras y el SLA falló con `error medido`. Los `Login` no se vieron afectados (evidencia 05). | [Verificado] |
| Otros campos y modos de aserción | `RESPONSE_BODY`, `RESPONSE_HEADERS`, `containsRegexes`, `matchesRegexes`, `invertCheck`, `anyMatch`. | [Por verificar] (solo `javap`) |
| Otros extractores (regex, boundary, XPath, CSS) | Existen en la API; no se usaron. | [Por verificar] |
| Validación de SLA | Se hace en código con `stats.overall()`: p95 contra `sla.p95.ms` y errores/muestras contra `sla.error.pct`. Con `-Dsla.p95.ms=1` el test falló con `p95 medido 7 ms > umbral 1 ms`. Con el servidor caído falló con `error medido 100.00%`. | [Verificado] |
| Aserciones de tiempo por petición (`duration`/`timeout` en el sampler o `children(...)`) | No se usaron. | [Por verificar] |

## 4. Qué reportes trae

| Tema | Hallazgo | Estado |
|---|---|---|
| Reporte HTML | `htmlReporter(directorio, nombre)` genera `directorio/nombre/index.html` junto con `statistics.json`, `content/`, `sbadmin2-1.0.7/` y `report.jtl`. | [Verificado] |
| HTML con un solo argumento | `htmlReporter(directorio)` crea además una subcarpeta con fecha y UUID dentro del directorio; por eso el arquetipo usa la forma de dos argumentos. El orden `(directorio, nombre)` se dedujo del resultado. | [Verificado] |
| JTL | `jtlWriter(directorio, archivo)` escribe un CSV con columnas `timeStamp, elapsed, label, responseCode, responseMessage, threadName, dataType, success, failureMessage, bytes, sentBytes, grpThreads, allThreads, URL, Latency, IdleTime, Connect`. | [Verificado] |
| Estadísticas en código | Tras `run()`: `stats.overall().samplesCount()`, `.errorsCount()`, `.sampleTime().perc95()`, `.mean()`, y `stats.duration()`. | [Verificado] |
| Percentiles disponibles | `perc90()`, `perc95()`, `perc99()`, `median()`, `min()`, `max()`. | [Verificado] `perc95` y `mean`; [Por verificar] el resto |
| Estadísticas por etiqueta | `stats.byLabel("Login").samplesCount()` funcionó y `stats.labels()` devolvió `[Checkout, AddToCart, Login]` (evidencia 09). Permite evaluar el SLA por petición. | [Verificado] |
| Directorio de reportes | JMeter exige un destino vacío o inexistente para el HTML; el arquetipo usa una carpeta con marca de tiempo por corrida. | [Verificado] que con marca de tiempo funciona; [Por verificar] el error al reutilizar un destino |
| Opciones del HTML | `timeGraphsGranularity`, `apdexThresholds`, `transactionApdexThresholds`. | [Por verificar] |
| Reportes en vivo (InfluxDB, Grafana, Datadog, Elasticsearch) y servicios en la nube | Hay listeners y módulos en la documentación; no se usaron. | [Por verificar] |
| Contenido del dashboard (gráficas de tiempos, throughput, percentiles) | Los archivos se generan; no se revisó cada gráfica. | [Por verificar] |

---

## Pendientes para v1

1. Evaluar el SLA por petición con `stats.byLabel(...)` (ya se sabe que funciona; falta definir umbrales por etiqueta).
2. Probar `Sharing.THREAD_GROUP` con varios thread groups, `randomOrder()` y el efecto de repetir usuario en un sistema real.
3. Medir el cliente HTTP por defecto y sus alternativas con una carga mayor.
4. Probar `htmlReporter` sobre un destino no vacío.
5. Probar otros extractores y aserciones (regex, boundary, encabezados).
6. Abrir el `plan.jmx` exportado en la interfaz gráfica de JMeter y comprobar si `jtlWriter` puede ir incluido en el JMX.
