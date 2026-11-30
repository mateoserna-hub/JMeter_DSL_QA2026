# Evidencia 05: una aserción fallida cuenta como error y rompe el SLA

> **Aclaración:** corrida contra el stub WireMock (no contra un sistema real). Las métricas no son línea base de ningún sistema.

## Cómo se provoca

`AssertionFailureFlowTest` (`@Tag("perf")` y `@Tag("negativo")`) ejecuta `OrdersApi.list()` con una aserción extra que no puede cumplirse:

```java
OrdersApi.list().children(responseAssertion().containsSubstrings("VALOR_QUE_NO_EXISTE"))
```

El test espera que `run(...)` lance `AssertionFailedError` con el mensaje de SLA y revisa el JTL. Usa 1 usuario, rampa 1 s y hold 3 s (restaura cualquier `-D` previo al terminar). No toca los flujos normales. Se puede excluir con `-DexcludedGroups=negativo`.

```bash
mvn test -Pstub -Dtest=AssertionFailureFlowTest
```

## Resultado

```
[perf] env=local profile=load base.url=http://localhost:8089 users=1 ramp=1s hold=3s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] muestras=15 errores=7 p95=7 ms media=8 ms duración=4 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in com.equipo.perf.flows.AssertionFailureFlowTest
[INFO] BUILD SUCCESS
```

El build es verde porque el test **espera** la falla. Los 7 errores son las 7 peticiones `ListOrders`; los `Login` no fallaron. Filas del JTL:

```
1796048596460,9,ListOrders,200,OK,Thread Group 1-1,text,false,Test failed: text expected to contain /VALOR_QUE_NO_EXISTE/,244,...
```

La respuesta HTTP fue 200, pero `success=false`: la aserción es lo que marca el error. El mensaje de SLA incluye `error medido` y `sla.error.pct`.

## Confirmación: no es un fallo real del build

`mvn clean test -Pstub` ejecuta `AssertionFailureFlowTest` y termina en verde, porque el test **espera** el fallo (`assertThrows(AssertionFailedError.class, ...)`). Lo que se ve en el log (`errores=7`) es el comportamiento esperado, no una falla.

Tres comprobaciones, todas contra el stub embebido:

| Comando | Resultado |
|---|---|
| `mvn clean test -Pstub -Dgroups=negativo` | Solo corre `AssertionFailureFlowTest`: 1 test, BUILD SUCCESS |
| `mvn clean test -Pstub -DexcludedGroups=negativo -Dtest=AssertionFailureFlowTest,ReportsTest,EnvConfigTest` | El test negativo no corre (17 tests, solo `ReportsTest` y `EnvConfigTest`): BUILD SUCCESS |
| `mvn test -Pstub -Dtest=AssertionFailureFlowTest -Dsla.error.pct=100` | **Control:** con el SLA relajado el SLA no falla y el test se pone rojo: `Expected org.opentest4j.AssertionFailedError to be thrown, but nothing was thrown`. Demuestra que el test comprueba algo real |

Cómo lanzarlo: `mvn clean test -Pstub -Dgroups=negativo`. Cómo excluirlo: `-DexcludedGroups=negativo`.
