# Evidencia 04: los valores del CSV llegan al stub sin literales `${...}`

> **Aclaración:** corrida contra el stub WireMock (no contra un sistema real). Las métricas no son línea base de ningún sistema.

## Qué valida el stub

- `POST /api/login`: solo acepta el par `user`/`pass` de una fila de `data/users.csv` (`matchesJsonPath` con `equalTo` sobre `$.user` y `$.pass`, un mapping por fila). Cualquier otra cosa responde 401.
- `POST /api/cart`: exige `Authorization: Bearer <token>` (sin el literal `${TOKEN}`) y un `$.sku` que sea uno de los SKU del CSV (`matchesJsonPath` con `matches`). SKU inválido responde 400; sin token, 401.

Comprobación directa con `curl` contra el stub: `usuario01/clave-ficticia-01` y `usuario05/clave-ficticia-05` dan 200; el par cruzado `usuario01/clave-ficticia-02` da 401; el cuerpo con literales `{"user":"${USER}","pass":"${PASS}"}` da 401; SKU-1003 da 200; SKU-9999 y `${SKU}` dan 400.

## Corrida positiva: CSV real

```bash
mvn test -Pstub -Dtest=CheckoutFlowTest -Dusers=3 -Dramp.seconds=1 -Dhold.seconds=8
```

```
[stub] WireMock embebido en http://localhost:8089 (mappings en stub/mappings)
[perf] env=local profile=load base.url=http://localhost:8089 users=3 ramp=1s hold=8s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] reportes en target/reports/CheckoutFlowTest/20261130-092353
[perf] muestras=76 errores=0 p95=5 ms media=4 ms duración=10 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 10.38 s -- in com.equipo.perf.flows.CheckoutFlowTest
[stub] WireMock embebido detenido
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Desglose del JTL: 27 `Login` 200, 25 `AddToCart` 200, 24 `Checkout` 201, todos con `success=true`. Como el stub rechaza literales, que haya 0 errores demuestra que `${USER}`, `${PASS}` y `${SKU}` se resolvieron con valores del CSV y que `${TOKEN}` se resolvió con el token extraído.

## Control negativo: CSV con usuarios que el stub no conoce

```bash
mvn test -Pstub -Dtest=CheckoutFlowTest -Dusers=3 -Dramp.seconds=1 -Dhold.seconds=8 -Ddata.file=data/negativo/users-no-registrados.csv
```

```
[stub] WireMock embebido en http://localhost:8089 (mappings en stub/mappings)
[perf] env=local profile=load base.url=http://localhost:8089 users=3 ramp=1s hold=8s think=500ms sla.p95=1000ms sla.error=1.0% data=data/negativo/users-no-registrados.csv
[perf] reportes en target/reports/CheckoutFlowTest/20261130-092412
[perf] muestras=76 errores=76 p95=11 ms media=4 ms duración=9 s
org.opentest4j.AssertionFailedError: SLA incumplido (ambiente 'local'): error medido 100.00% (76 de 76) > umbral 1.00% (sla.error.pct)
[stub] WireMock embebido detenido
[INFO] BUILD FAILURE
```

Desglose del JTL: 27 `Login` 401, 25 `AddToCart` 401, 24 `Checkout` 401, todos con `success=false`. Confirma que el stub valida de verdad y que el SLA falla cuando los datos no son válidos.

`data/negativo/users-no-registrados.csv` existe solo para este control.

> Los mappings `login.json` y `cart.json` se generan con `java scripts/GenerarMappings.java` a partir de `data/users.csv`. Para regenerarlos o comprobar que están sincronizados: `java scripts/GenerarMappings.java --check` (ver README).
