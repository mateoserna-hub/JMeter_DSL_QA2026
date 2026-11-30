# perf-arquetipo

Arquetipo Maven de pruebas de performance con [JMeter DSL](https://abstracta.github.io/jmeter-java-dsl/) (Abstracta) y JUnit 5. Versión: v0.

## Objetivo

Dar a varios equipos una base común para escribir pruebas de performance:

- Cambiar URL, usuarios, duración y perfil de carga sin editar Java.
- Un flujo nuevo es una clase pequeña; las peticiones se reutilizan entre flujos.
- Mismos reportes (HTML y JTL) y mismo criterio de SLA (p95 y % de error) en todos los equipos.

## Prerrequisitos

| Herramienta | Versión |
|---|---|
| JDK | 17 o superior (el código compila con `--release 17`) |
| Maven | 3.9 o superior |
| Docker con Compose | Solo si usas el stub por Docker |

## Levantar el stub

No hay un sistema demo real. El stub WireMock escucha en **http://localhost:8089** y expone:

| Petición | Respuesta |
|---|---|
| `POST /api/login` | 200 `{"token":"..."}` |
| `POST /api/cart` | 200 (exige `Authorization: Bearer ...`) |
| `POST /api/checkout` | 201 (exige `Authorization: Bearer ...`) |
| `GET /api/orders` | 200 (exige `Authorization: Bearer ...`) |

Sin el encabezado, las tres últimas responden 401. El stub valida los datos: `login` solo acepta pares `user`/`pass` de `data/users.csv` (si no, 401) y `cart` solo acepta SKU del CSV (si no, 400); un literal sin resolver como `${TOKEN}` o `${SKU}` se rechaza. `login.json` y `cart.json` se **generan** a partir de `data/users.csv` (ver abajo); `checkout.json` y `orders.json` son fijos. Los mappings están en `stub/mappings/` y los leen las dos modalidades. **Usa una u otra, no ambas a la vez** (comparten el puerto 8089).

**Regenerar los mappings desde `users.csv`**

Si cambias `data/users.csv` (usuarios, claves o SKU), regenera los mappings con el script del repo. Solo necesita un JDK 17 o superior, no instala nada:

```bash
java scripts/GenerarMappings.java            # escribe stub/mappings/login.json y cart.json
java scripts/GenerarMappings.java --check    # no escribe; sale con código 1 si están desactualizados
```

Haz el `--check` antes de abrir un PR. Para usar otro CSV u otra carpeta: `java scripts/GenerarMappings.java [--check] <users.csv> <carpeta-mappings>`. El script exige las columnas `USER`, `PASS` y `SKU` y rechaza valores vacíos o con comillas.

**Modalidad principal: Docker**

```bash
docker compose up -d      # levantar
docker compose down       # bajar
```

**Modalidad embebida: `-Pstub`**

```bash
mvn clean test -Pstub
```

Con `-Pstub`, un `LauncherSessionListener` de JUnit levanta WireMock antes de los tests y lo detiene al final. Ese código solo existe con el perfil.

> **Importante:** al alternar entre ejecutar con `-Pstub` y ejecutar sin perfil (p. ej. contra Docker), usa `mvn clean`. Si queda en `target/` el archivo de servicio del perfil, JUnit falla con `ServiceConfigurationError`.

## Cómo ejecutar

```bash
# Todo (unitarios + flujos) contra el stub embebido, ambiente local
mvn clean test -Pstub

# Contra el stub de Docker (docker compose up -d antes)
mvn clean test

# Solo tests unitarios (sin cargas)
mvn clean test -DexcludedGroups=perf

# Pruebas negativas y de verificación (ver "Etiquetas")
mvn clean test -Pstub -Dgroups=negativo             # solo la aserción fallida a propósito
mvn clean test -Pstub -DexcludedGroups=negativo     # todo menos esa prueba
mvn clean test -Pstub -Dgroups=verificacion         # solo el reparto de filas del CSV

# Un solo flujo
mvn clean test -Pstub -Dtest=CheckoutFlowTest

# Otro ambiente, perfil y carga
mvn clean test -Denv=stg -Dprofile=stress
mvn clean test -Denv=qa -Dusers=5 -Dhold.seconds=60
```

Al arrancar, cada flujo imprime la configuración resuelta (`[perf] env=... users=... hold=...`), una advertencia si hay más hilos que filas en el CSV y, al terminar, un resumen de muestras, errores y p95.

### Etiquetas

| Etiqueta | Qué cubre | Resultado esperado |
|---|---|---|
| `perf` | Los flujos y las pruebas que usan carga. Los tests unitarios de core no la llevan. | Verde si se cumple el SLA |
| `negativo` | `AssertionFailureFlowTest`: provoca una aserción fallida a propósito. | **Verde.** El test espera el fallo del SLA con `assertThrows`; si el SLA no fallara, el test se pondría rojo. Los `errores=7` que imprime son esperados. |
| `verificacion` | `CsvDistributionTest` (reparto de filas del CSV leyendo el journal de WireMock) y `JmxExportFlowTest` (exportación a JMX). Siempre apuntan a `localhost` y se omiten si el stub no responde. | Verde |

Ambas pruebas son cortas (unos 5 s y 2 s) y corren por defecto con `mvn clean test -Pstub`.

### Ambientes

| Ambiente | `base.url` | Usuarios | Hold |
|---|---|---|---|
| `local` (por defecto) | http://localhost:8089 | 2 | 30 s |
| `qa` | https://qa.example.com | 3 | 30 s |
| `stg` | https://stg.example.com | 5 (con `stress`: 15) | 30 s |

Los dominios `*.example.com` son marcadores de posición. Cámbialos en `src/test/resources/env/<env>.properties` o con `-Dbase.url=...`.

### Claves de configuración

`base.url`, `users`, `ramp.seconds`, `hold.seconds`, `think.time.ms`, `sla.p95.ms`, `sla.error.pct`, `data.file`, `profile`. Todas son obligatorias; si falta una, el archivo de ambiente o el archivo de datos, la ejecución falla antes de arrancar la carga con un mensaje que nombra la clave o ruta y el ambiente.

### Tabla de precedencia

De mayor a menor prioridad:

| # | Fuente | Ejemplo |
|---|---|---|
| 1 | Propiedad de sistema `-D` | `-Dusers=5` |
| 2 | `env/<env>.properties` | `env/stg.properties` |
| 3 | `env/default.properties` | `profile=load` |

El ambiente se elige con `-Denv=<local\|qa\|stg>`; por defecto, `local`.

### Perfiles (`-Dprofile=smoke|load|stress`)

Se aplican sobre la configuración ya resuelta:

| Perfil | Usuarios | Ramp | Hold |
|---|---|---|---|
| `smoke` | 1 | 1 s | 30 s |
| `load` (por defecto, definido en `default.properties`) | los resueltos | los resueltos | los resueltos |
| `stress` | resueltos × 3 | sin cambio | sin cambio |

Un valor explícito por `-Dusers`, `-Dramp.seconds` o `-Dhold.seconds` se usa **tal cual con cualquier perfil**: no se multiplica ni se reemplaza. Por ejemplo, `-Denv=stg -Dprofile=stress` da 15 usuarios (5 × 3), pero `-Denv=stg -Dprofile=stress -Dusers=5` da 5.

> `stress` triplica los hilos: el CSV debe tener al menos tantas filas como hilos (ver [Datos de prueba](#datos-de-prueba)). El `data/users.csv` de ejemplo tiene 20 filas y cubre `stress` en `local` (6 hilos), `qa` (9) y `stg` (15).

### SLA

Al terminar, el flujo falla si, sobre el total de muestras:

- p95 > `sla.p95.ms`, o
- % de error (errores / muestras × 100) > `sla.error.pct`.

El mensaje incluye el valor medido y el umbral. Una corrida sin muestras también falla.

## Reportes

Cada ejecución escribe en `target/reports/<Flujo>/<yyyyMMdd-HHmmss>/`:

| Archivo | Contenido |
|---|---|
| `html/index.html` | Reporte HTML de JMeter (dashboard) |
| `resultados.jtl` | Resultados por muestra en CSV |
| `plan.jmx` | Plan de carga en JMX. **Solo con `-Djmx.export=true`** (ver [Exportar el plan a JMX](#exportar-el-plan-a-jmx)) |

## Estructura

```
src/test/java/com/equipo/perf/
├── core/                         # sin negocio
│   ├── config/EnvConfig.java, LoadProfile.java
│   ├── BaseFlowTest.java         # plantilla: arma plan, ejecuta, valida SLA
│   ├── Reports.java              # htmlReporter + jtlWriter
│   └── Feeders.java              # csvDataSet
├── api/                          # un método = una petición
│   └── AuthApi, CartApi, CheckoutApi, OrdersApi (+ ApiSupport, interno)
├── flows/
│   ├── support/AuthenticatedFlowTest.java   # prelude() = AuthApi.login()
│   ├── CheckoutFlowTest.java
│   ├── OrderHistoryFlowTest.java
│   └── AssertionFailureFlowTest.java        # prueba negativa (@Tag negativo)
├── verificacion/CsvDistributionTest.java    # reparto de filas del CSV (@Tag verificacion)
├── verificacion/JmxExportFlowTest.java      # exportación a JMX (@Tag verificacion)
└── stub/WireMockLauncherListener.java       # solo con -Pstub
src/test/resources/env/{default,local,qa,stg}.properties
data/users.csv                    # USER,PASS,SKU (datos ficticios)
data/negativo/                    # CSV de control negativo (usuarios que el stub rechaza)
scripts/GenerarMappings.java      # genera stub/mappings/login.json y cart.json desde users.csv
stub/mappings/                    # mappings WireMock (Docker y embebido)
docker-compose.yml
docs/{decisions,research,evidence}/
```

Detalles y motivos en [`docs/decisions/001-estructura-arquetipo.md`](docs/decisions/001-estructura-arquetipo.md).

### Exportar el plan a JMX

Opcional y **desactivado por defecto**: sin la bandera, la ejecución es idéntica y no se escribe nada extra.

```bash
mvn clean test -Pstub -Dtest=CheckoutFlowTest -Djmx.export=true
```

Deja el archivo junto al reporte, en `target/reports/<Flujo>/<yyyyMMdd-HHmmss>/plan.jmx`, y el log lo avisa (`[perf] plan exportado a ...`). Solo el valor `true` (sin distinguir mayúsculas) activa la exportación; otro valor, como `yes`, imprime una advertencia y no exporta. Es una bandera `-D` suelta: no es una clave de `env/*.properties`.

Qué contiene el JMX:

| Incluye | No incluye |
|---|---|
| CSV Data Set (`data/users.csv`), valores por defecto HTTP (host y puerto resueltos), thread group con los usuarios, rampa y duración resueltos, peticiones, extractor, aserciones y pausas | Los listeners de reporte (`htmlReporter` y `jtlWriter`) |

Los listeners se omiten a propósito: `htmlReporter` es una clase propia de la DSL y JMeter solo no la reconoce (el JMX no abre y falla con `CannotResolveClassException`), y ambos apuntan al directorio de esa corrida. El plan que se ejecuta en el test sí los lleva.

Cómo ejecutarlo con JMeter (verificado con 5.6.3, en modo headless):

```bash
# data/users.csv está como ruta relativa: ejecuta desde la raíz del proyecto o enlaza la carpeta data
jmeter -n -t target/reports/CheckoutFlowTest/<fecha>/plan.jmx -l /tmp/resultado.jtl -j /tmp/jmeter.log
```

Cosas a tener en cuenta:

- El JMX tiene el host, el puerto y las rutas resueltos de esa corrida (`-Denv`, `-Dbase.url`, `-Dusers`...). Revísalo antes de compartirlo; no contiene credenciales, pero sí la URL del ambiente.
- Al ejecutarlo fuera de Maven no hay validación de SLA ni reporte HTML: eso lo hace `BaseFlowTest`. Agrega listeners en JMeter o usa `-l` y `-e -o` si los necesitas.
- Apertura en la interfaz gráfica de JMeter: **no verificada** (solo se ejecutó por línea de comandos).
- Si el directorio de reportes no se puede escribir, la exportación lanza `UncheckedIOException` con la ruta de `plan.jmx` y la corrida se detiene antes de arrancar la carga (cubierto por `JmxExportTest`).

## Cómo agregar un flujo

Regla: **un flujo nuevo = una clase en `flows/` + métodos en `api/` solo si la petición no existe.**

1. Revisa `api/`. Si la petición ya existe, reutilízala.
2. Si no existe, agrega un método estático en la clase `api/` de su dominio: una petición y al menos una validación.

   ```java
   public static DslHttpSampler cancel() {
     return ApiSupport.authorized(ApiSupport.postJson("Cancel", "/api/cancel", "{}"))
         .children(ApiSupport.statusIs("200"));
   }
   ```
3. Crea la clase del flujo en `flows/`. Si necesita sesión, extiende `AuthenticatedFlowTest`; si no, `BaseFlowTest`.

   ```java
   @Tag("perf")
   class CheckoutFlowTest extends AuthenticatedFlowTest {
     @Test
     void checkout() {
       run(CartApi.addItem(), CheckoutApi.checkout());
     }
   }
   ```
4. Si hace falta una ruta nueva en el stub, agrega un mapping en `stub/mappings/`.

No pongas URLs, usuarios ni duraciones en el flujo: salen de `env/*.properties` y del CSV.

## Datos de prueba

`data/users.csv` tiene las columnas `USER,PASS,SKU` con **20 filas** de datos ficticios (`usuario01..20`, `clave-ficticia-01..20`, `SKU-1001..1020`). La primera línea define los nombres de variable (`${USER}`, `${PASS}`, `${SKU}`). No guardes credenciales reales en el repositorio.

Si cambias el CSV y usas el stub, regenera los mappings (`java scripts/GenerarMappings.java`; ver [Levantar el stub](#levantar-el-stub)).

### El CSV debe tener al menos tantas filas como hilos

Cada hilo toma una fila nueva en cada iteración y todos los hilos comparten un único cursor sobre el archivo. Al llegar al final el cursor vuelve a la primera fila (evidencia [08](docs/evidence/08-reparto-csv.md)). Por eso, **si hay más hilos que filas, el mismo usuario del CSV lo usan varios hilos a la vez.**

Hilos que lanza cada ambiente y filas disponibles (20):

| Ambiente | Usuarios (`load`) | Hilos con `stress` (×3) | ¿Alcanzan las 20 filas? |
|---|---|---|---|
| `local` | 2 | 6 | Sí |
| `qa` | 3 | 9 | Sí |
| `stg` | 5 | 15 | Sí (con 15 hilos, cada uno usó un usuario distinto; evidencia [08](docs/evidence/08-reparto-csv.md)) |

Con `-Dusers` mayor que 20, o con un CSV recortado, los hilos superan las filas. Qué pasa en ese caso:

| Qué | Estado |
|---|---|
| **La corrida arranca igual y no falla**, pero imprime al inicio una advertencia con ambos valores: `[perf] ADVERTENCIA: hay más hilos que filas en el CSV: hilos=25, filas=20 (data/users.csv). ...` | Verificado: `-Dusers=25` sobre 20 filas avisó y terminó con 0 errores (evidencia [08](docs/evidence/08-reparto-csv.md)) |
| Con hilos iguales o menores que las filas no hay advertencia. | Verificado: `stg` con `stress` (15 hilos) no avisó |
| Las filas se reutilizan por turno: con 6 lecturas sobre 5 filas, la primera se usa dos veces. | Verificado (evidencia [08](docs/evidence/08-reparto-csv.md)) |
| Contra el stub no hay efecto, porque el stub no guarda estado. | Verificado |
| Contra un sistema real, el mismo usuario con varias sesiones simultáneas puede dar tokens invalidados, bloqueos de cuenta, límites por usuario, carritos compartidos o pedidos duplicados, y los errores resultantes inflan el % de error del SLA. | **No medido**: depende de cada sistema |

La advertencia la genera `Feeders.rowWarning` (cuenta las líneas no vacías del CSV sin el encabezado) y solo informa. Si el archivo no se puede leer, no avisa. Un test unitario (`UsersCsvTest`) falla si el CSV del proyecto no alcanza para `stress` en `local`, `qa` o `stg`.

Qué hacer si aparece:

1. Calcula los hilos de `stress`: usuarios del ambiente × 3, o el valor de `-Dusers` si lo fijas a mano.
2. Agrega filas a `data/users.csv` hasta tener al menos esa cantidad. Con datos ficticios en este repositorio; en un sistema real, con usuarios de prueba aprobados por el equipo dueño.
3. Si usas el stub, regenera los mappings: `java scripts/GenerarMappings.java`.
4. Si el sistema real admite sesiones simultáneas del mismo usuario, puedes dejar menos filas; deja constancia de esa decisión en el PR.

## Evidencia

Corridas de la configuración por ambiente contra el stub: [`docs/evidence/`](docs/evidence/). Esas métricas no son línea base de ningún sistema real.

## Más documentación

- [Nota 001: estructura del arquetipo](docs/decisions/001-estructura-arquetipo.md)
- [Ficha JMeter DSL v0.5](docs/research/jmeter-dsl-ficha-v0.5.md)
- [Plantilla de PR](.github/pull_request_template.md)
