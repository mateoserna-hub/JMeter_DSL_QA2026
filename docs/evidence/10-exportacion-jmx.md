# Evidencia 10: exportación opcional del plan a JMX (`-Djmx.export=true`)

> **Aclaración:** corridas contra el stub WireMock (no contra un sistema real). Las métricas no son línea base de ningún sistema real. El cambio está en `core/` y **pendiente de revisión** del líder y su suplente.

Entorno: Temurin 21.0.11, Maven 3.9.9, jmeter-java-dsl 2.3 (núcleo JMeter 5.6.3) y JMeter 5.6.3 instalado en el sistema (`jmeter` de Homebrew).

## 1. Por defecto no cambia nada

```bash
mvn clean test -Pstub -Dtest=CheckoutFlowTest -Dusers=2 -Dramp.seconds=1 -Dhold.seconds=5
```

```
[perf] env=local profile=load base.url=http://localhost:8089 users=2 ramp=1s hold=5s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] muestras=33 errores=0 p95=7 ms media=5 ms duración=6 s
[INFO] BUILD SUCCESS
```

Archivos en `target/reports/CheckoutFlowTest/<fecha>/`: `html/index.html`, `html/report.jtl`, `html/statistics.json`, `resultados.jtl`. **No hay `plan.jmx`.**

## 2. Con la bandera se guarda junto al reporte

```bash
mvn test -Pstub -Dtest=CheckoutFlowTest -Dusers=2 -Dramp.seconds=1 -Dhold.seconds=5 -Djmx.export=true
```

```
[perf] plan exportado a target/reports/CheckoutFlowTest/<fecha>/plan.jmx (sin listeners de reporte)
[perf] muestras=33 errores=0 p95=15 ms media=5 ms duración=6 s
[INFO] BUILD SUCCESS
```

`html/`, `resultados.jtl` y `plan.jmx` quedan en el mismo directorio. El JMX pesa 11 582 bytes. `xmllint --noout` lo da por bien formado, tiene 0 referencias a `us.abstracta` y 0 `ResultCollector`, y contiene `CSVDataSet`, `ThreadGroup` (2 hilos, rampa 1, duración 6), tres `HTTPSamplerProxy` (`Login`, `AddToCart`, `Checkout`), `JSONPostProcessor`, `ResponseAssertion` y `TestAction` (las pausas). No contiene `password`, `secret` ni `api key`.

## 3. Hallazgo: con los listeners, el JMX no abre en JMeter

La primera versión exportaba el plan completo, con `htmlReporter` y `jtlWriter`. Al abrirlo con JMeter 5.6.3:

```
jmeter -n -t plan.jmx -l cli.jtl
Error in NonGUIDriver java.lang.IllegalArgumentException: Problem loading XML from:'/private/tmp/jmxrun/plan.jmx'.
CannotResolveClassException: us.abstracta.jmeter.javadsl.core.listeners.HtmlReporter$AutoFlushingResultCollector
rc=1
```

`htmlReporter` es una clase de la DSL que JMeter solo no conoce. Los primeros tests (que releían el archivo con `DslTestPlan.fromJmx`) pasaban porque ese camino sí tiene la DSL en el classpath: **no demostraban que abriera en JMeter**. Corrección: el plan exportado se arma sin los listeners de reporte (que además apuntaban al directorio de esa corrida). El plan que se ejecuta en Maven no cambió.

## 4. El JMX corregido abre y corre en JMeter 5.6.3

Se copió el `plan.jmx` a un directorio aparte (`/tmp/jmxrun`, con un enlace a `data/`) para no tocar los reportes del proyecto, con el stub levantado:

```bash
jmeter -n -t plan.jmx -l cli.jtl -j jmeter.log
```

```
rc=0
summary =     33 in 00:00:06 =    5.5/s Avg:     6 Min:     3 Max:    55 Err:     0 (0.00%)
```

JTL de la CLI: 12 `Login` 200, 11 `AddToCart` 200, 10 `Checkout` 201, todos `success=true`; 0 líneas `ERROR` en `jmeter.log`. Como el stub solo acepta valores del CSV y un token real, esto confirma que el CSV, la correlación del token, las aserciones y las pausas funcionan fuera de la DSL. Mismo número de muestras que la corrida de Maven (33). El JTL original del proyecto no se modificó (mismo hash antes y después).

**No se verificó** la apertura en la interfaz gráfica de JMeter, solo en línea de comandos.

## 5. Pruebas automáticas

| Prueba | Qué comprueba |
|---|---|
| `JmxExportTest` (6, unitaria, sin etiqueta) | Solo `true` activa la bandera; un valor no reconocido avisa; la ruta es `plan.jmx` junto al reporte; desactivado no crea archivos ni directorios; si no se puede escribir falla con un mensaje que nombra `plan.jmx`; activado genera el archivo y la DSL puede releerlo |
| `JmxExportFlowTest` (2, `@Tag("verificacion")`) | Corrida real mínima: sin bandera no hay `plan.jmx` y el HTML y el JTL siguen; con bandera hay `plan.jmx` con las peticiones del flujo, sin `us.abstracta` ni `ResultCollector`, y el HTML sigue generándose |

Control de que la prueba no es vacua: se reintrodujo a propósito el error original (exportar con los listeners) y falló con `El JMX no debe depender de clases de la DSL ==> expected: <false> but was: <true>`. Se restauró el código después.

## 6. Suite completa

```bash
mvn clean test -Pstub
```

```
[INFO] Tests run: 56, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Los flujos `OrderHistoryFlowTest` y `CheckoutFlowTest` dieron 0 errores. En `target/reports/` solo apareció un `plan.jmx`: el de `JmxExportFlowTest`.
