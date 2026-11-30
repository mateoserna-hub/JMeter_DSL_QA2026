# Evidencia 08: reparto de filas del CSV entre hilos (DSL 2.3)

> **Aclaración:** corrida contra el stub WireMock (no contra un sistema real). Las métricas no son línea base de ningún sistema.

`CsvDistributionTest` (`@Tag("verificacion")`) ejecuta planes DSL pequeños contra el stub y lee del journal de WireMock (`GET /__admin/requests`) el cuerpo que realmente llegó en cada `login` y `cart`. No depende del JTL: ve lo que recibió el servidor.

```bash
mvn clean test -Pstub -Dtest=CsvDistributionTest      # o: -Dgroups=verificacion
```

Datos: `data/users.csv` tiene **20 filas** (`usuario01..20`, `SKU-1001..1020`). Los casos de reciclado, compartición y fin de datos usan un fixture temporal con las **primeras 5 filas** (o 3, en el caso de fin de datos), para que el resultado no dependa del tamaño del archivo. El último caso usa el archivo completo. Cada plan hace `AuthApi.login()` y `CartApi.addItem()`.

## Resultados

| Caso | Plan | Qué llegó al stub | Conclusión |
|---|---|---|---|
| Reciclado | 1 hilo, 12 iteraciones, 5 filas | `usuario01,02,03,04,05,01,02,03,04,05,01,02` | Al terminar el archivo vuelve a la primera fila (por defecto no se detiene) |
| Misma fila por iteración | el mismo plan | El SKU de cada `cart` es el de la fila del `login` de esa iteración (`SKU-1001+i%5`) | Las tres columnas salen de una sola fila por iteración |
| Compartición por defecto | 3 hilos × 2 iteraciones = 6 lecturas | `usuario01`×2, `usuario02..05`×1 | Los hilos comparten un único cursor: ninguna fila se repite antes de agotar el archivo (equivale a `Sharing.ALL_THREADS`) |
| `sharedIn(Sharing.THREAD)` | 3 hilos × 2 iteraciones | `usuario01`×3, `usuario02`×3 | Cada hilo tiene su propio cursor y recorre el archivo desde la primera fila |
| 15 hilos y el CSV completo | 15 hilos × 1 iteración, 20 filas | 15 usuarios distintos, 0 errores | Con las 20 filas ningún usuario se repite: es el caso `stress` de `stg` (5 × 3) |
| `stopThreadOnEOF()` | 1 hilo, 10 iteraciones, CSV de 3 filas | `login`: `usuario01,02,03`; `cart`: `SKU-1001,1002,1003` | El hilo se detiene al agotar el archivo: 3 iteraciones de 10, sin peticiones extra ni errores |

En todos los casos hubo 0 errores: el stub solo acepta valores reales del CSV (ver evidencia 04). `-Dgroups=verificacion` ejecutó 5 tests, 0 fallos.

## Control de que el test no es vacuo

Con la expectativa cambiada a propósito (4 filas en vez de 5, y `usuario02`×2 en vez de ×3) el test falló mostrando lo recibido:

```
expected: <[usuario01, usuario02, usuario03, usuario04, usuario01, ...]>
 but was: <[usuario01, usuario02, usuario03, usuario04, usuario05, usuario01, usuario02, usuario03, usuario04, usuario05, usuario01, usuario02]>
expected: <{usuario02=2, usuario01=3}> but was: <{usuario01=3, usuario02=3}>
```

Se restauró el test después del control.

## Límites

- `Sharing.THREAD_GROUP` solo se vio por `javap`. Con un único thread group se comporta igual que `ALL_THREADS`; la diferencia con varios thread groups no se probó.
- No se probó `randomOrder()` ni `ignoreFirstLine()`.
- Las filas se reparten por turno de lectura, no por usuario. Con más hilos que filas un mismo usuario del CSV queda activo en varios hilos a la vez; contra el stub eso no tiene efecto, pero contra un sistema real depende de si admite sesiones simultáneas del mismo usuario. **No se midió contra un sistema real.**

## Con el CSV de 20 filas: advertencia de hilos frente a filas

Desde que el CSV tiene 20 filas, `BaseFlowTest` imprime una advertencia (sin fallar) cuando los hilos resueltos superan las filas (`Feeders.rowWarning`; cambio en `core/` pendiente de revisión del líder y su suplente).

**Más hilos que filas: 25 hilos sobre 20 filas**

```bash
mvn test -Pstub -Dtest=CheckoutFlowTest -Dusers=25 -Dramp.seconds=2 -Dhold.seconds=5
```

```
[perf] env=local profile=load base.url=http://localhost:8089 users=25 ramp=2s hold=5s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] ADVERTENCIA: hay más hilos que filas en el CSV: hilos=25, filas=20 (data/users.csv). Las filas se reutilizarán y un mismo usuario puede estar activo en varios hilos a la vez. Agrega filas al CSV o confirma que el sistema admite sesiones simultáneas del mismo usuario.
[perf] muestras=448 errores=0 p95=3 ms media=2 ms duración=7 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

La advertencia indica ambos valores y el build sigue en verde.

**Hilos que caben en el CSV: `stg` con `stress` (15 hilos sobre 20 filas)**

```bash
mvn test -Pstub -Denv=stg -Dprofile=stress -Dbase.url=http://localhost:8089 -Dtest=CheckoutFlowTest -Dramp.seconds=2 -Dhold.seconds=5
```

```
[perf] env=stg profile=stress base.url=http://localhost:8089 users=15 ramp=2s hold=5s think=500ms sla.p95=1200ms sla.error=0.5% data=data/users.csv
[perf] muestras=269 errores=0 p95=3 ms media=2 ms duración=7 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

No hay línea `ADVERTENCIA`. (Una primera ejecución olvidó `-Dbase.url` y apuntó a `https://stg.example.com`, que no resuelve: dio 270 errores de conexión sin llegar al stub; se descartó y se repitió con el comando de arriba.)

**Tests unitarios que lo cubren** (sin etiqueta, corren con `-DexcludedGroups=perf`):

- `FeedersTest` (8): conteo de filas sin encabezado ni líneas en blanco; advierte con hilos mayores que filas indicando `hilos=` y `filas=`; no advierte si son iguales o menores; no falla si el archivo no se puede leer.
- `UsersCsvTest` (2): el CSV tiene encabezado `USER,PASS,SKU`, 3 columnas sin vacíos ni usuarios repetidos, y alcanza para `stress` en cada ambiente. Con el CSV anterior de 5 filas falla con `Con stress, 'local' lanza 6 hilos pero data/users.csv tiene 5 filas`.
