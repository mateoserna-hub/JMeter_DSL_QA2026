# Evidencia B1 3: qa-users-hold-explicitos

> **Aclaración:** corrida contra el **stub WireMock embebido** (`-Pstub`, http://localhost:8089), no contra `qa` ni `stg` reales. Las métricas (muestras, p95, errores) **no son línea base de ningún sistema real**.

Repetida con el **stub final**: valida el cuerpo de `login` y `cart` contra `data/users.csv` (mappings generados con `scripts/GenerarMappings.java`). Reemplaza la corrida anterior, que se hizo con un stub sin esa validación.

## Comando

```bash
mvn test -Pstub -Denv=qa -Dusers=5 -Dhold.seconds=60 -Dbase.url=http://localhost:8089
```

## Qué se verifica

`-Dusers=5` y `-Dhold.seconds=60` ganan sobre `qa.properties` (3 usuarios, hold 30 s) con el perfil `load` por defecto.

## Cómo leer la salida

- Las líneas `[perf] env=... users=... hold=...` con el ambiente y la carga pedidos corresponden a `OrderHistoryFlowTest` y `CheckoutFlowTest`.
- El tercer bloque `[perf]` (`users=1 ramp=1s hold=3s`, `errores=7`) es `AssertionFailureFlowTest`. Usa su propia carga mínima (restaura los `-D` al terminar) y sus 7 errores son esperados: el test espera que el SLA falle y por eso el build es verde (evidencia 05). Sí hereda el ambiente (`sla.*`).
- `Tests run: 37` = 30 unitarios + 3 flujos (incluido el negativo) + 4 de `CsvDistributionTest` (evidencia 08).

## Salida resumida

Se conservan las líneas `[stub]` y `[perf]`, el resultado de cada clase de test y el del build.

```
[stub] WireMock embebido en http://localhost:8089 (mappings en stub/mappings)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.equipo.perf.core.ReportsTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.072 s -- in com.equipo.perf.core.config.EnvConfigTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.equipo.perf.core.config.LoadProfileTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.equipo.perf.core.BaseFlowTestSlaTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.995 s -- in com.equipo.perf.verificacion.CsvDistributionTest
[perf] env=qa profile=load base.url=http://localhost:8089 users=5 ramp=5s hold=60s think=500ms sla.p95=1500ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/OrderHistoryFlowTest/20261130-100232
[perf] muestras=1235 errores=0 p95=3 ms media=2 ms duración=66 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 66.40 s -- in com.equipo.perf.flows.OrderHistoryFlowTest
[perf] env=qa profile=load base.url=http://localhost:8089 users=5 ramp=5s hold=60s think=500ms sla.p95=1500ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/CheckoutFlowTest/20261130-100339
[perf] muestras=935 errores=0 p95=3 ms media=2 ms duración=66 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 66.14 s -- in com.equipo.perf.flows.CheckoutFlowTest
[perf] env=qa profile=load base.url=http://localhost:8089 users=1 ramp=1s hold=3s think=500ms sla.p95=1500ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/AssertionFailureFlowTest/20261130-100445
[perf] muestras=15 errores=7 p95=3 ms media=2 ms duración=4 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.859 s -- in com.equipo.perf.flows.AssertionFailureFlowTest
[stub] WireMock embebido detenido
[INFO] Tests run: 37, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
