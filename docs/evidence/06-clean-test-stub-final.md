# Evidencia 06: `mvn clean test -Pstub` con el código final

> **Aclaración:** corrida contra el **stub WireMock embebido** (`-Pstub`, http://localhost:8089). Las métricas **no son línea base de ningún sistema real**.

Repetida con la exportación opcional a JMX, `data/users.csv` de 20 filas y los mappings generados con `scripts/GenerarMappings.java` (`--check` en 0).

```bash
mvn clean test -Pstub
```

## Cómo leer la salida

- Los bloques `[perf]` con `users=2 ... hold=30s` son `OrderHistoryFlowTest` y `CheckoutFlowTest`: **0 errores** en ambos y sin `plan.jmx` (la bandera no está activa).
- Los dos bloques `users=1 ramp=1s hold=3s` con `errores=0` son `JmxExportFlowTest` (sin y con `-Djmx.export=true`); el que dice `plan exportado a ...` es el de la bandera.
- El bloque `users=1 ramp=1s hold=3s` con `errores=7` es `AssertionFailureFlowTest`: sus errores son esperados y el build es verde (evidencia 05).
- No hay líneas `ADVERTENCIA`.
- `Tests run: 56` = 46 unitarios + 3 flujos (incluido el negativo) + 7 de verificación (`CsvDistributionTest` 5 y `JmxExportFlowTest` 2).

## Salida resumida

```
[stub] WireMock embebido en http://localhost:8089 (mappings en stub/mappings)
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.507 s -- in com.equipo.perf.core.JmxExportTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0 s -- in com.equipo.perf.core.ReportsTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.064 s -- in com.equipo.perf.core.config.EnvConfigTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.equipo.perf.core.config.LoadProfileTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.043 s -- in com.equipo.perf.core.FeedersTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in com.equipo.perf.core.UsersCsvTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.equipo.perf.core.BaseFlowTestSlaTest
[perf] env=local profile=load base.url=http://localhost:8089 users=1 ramp=1s hold=3s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/JmxExportFlowTest/20261130-110756
[perf] plan exportado a target/reports/JmxExportFlowTest/20261130-110756/plan.jmx (sin listeners de reporte)
[perf] muestras=15 errores=0 p95=9 ms media=7 ms duración=4 s
[perf] env=local profile=load base.url=http://localhost:8089 users=1 ramp=1s hold=3s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/JmxExportFlowTest/20261130-110802
[perf] muestras=15 errores=0 p95=6 ms media=5 ms duración=4 s
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 10.27 s -- in com.equipo.perf.verificacion.JmxExportFlowTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.828 s -- in com.equipo.perf.verificacion.CsvDistributionTest
[perf] env=local profile=load base.url=http://localhost:8089 users=2 ramp=5s hold=30s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/OrderHistoryFlowTest/20261130-110807
[perf] muestras=264 errores=0 p95=4 ms media=3 ms duración=35 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 35.87 s -- in com.equipo.perf.flows.OrderHistoryFlowTest
[perf] env=local profile=load base.url=http://localhost:8089 users=2 ramp=5s hold=30s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/CheckoutFlowTest/20261130-110843
[perf] muestras=198 errores=0 p95=6 ms media=3 ms duración=35 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 35.90 s -- in com.equipo.perf.flows.CheckoutFlowTest
[perf] env=local profile=load base.url=http://localhost:8089 users=1 ramp=1s hold=3s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/AssertionFailureFlowTest/20261130-110919
[perf] muestras=15 errores=7 p95=2 ms media=2 ms duración=4 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.669 s -- in com.equipo.perf.flows.AssertionFailureFlowTest
[stub] WireMock embebido detenido
[INFO] Tests run: 56, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Reportes HTML generados (uno por flujo):

```
target/reports/OrderHistoryFlowTest/<fecha>/html/index.html
target/reports/CheckoutFlowTest/<fecha>/html/index.html
target/reports/AssertionFailureFlowTest/<fecha>/html/index.html
target/reports/JmxExportFlowTest/<fecha>/html/index.html
```
