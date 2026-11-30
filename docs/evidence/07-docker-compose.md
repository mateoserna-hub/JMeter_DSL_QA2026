# Evidencia 07: `docker compose up -d` con los mappings regenerados

> **Aclaración:** corrida contra el stub WireMock en Docker (no contra un sistema real). Las métricas no son línea base de ningún sistema.

Repetida con los mappings finales (`login.json` y `cart.json` generados con `java scripts/GenerarMappings.java`; `--check` terminó en 0 antes de levantar el contenedor). Reemplaza la corrida anterior.

Entorno: Docker 29.8.1 con Docker Desktop, imagen `wiremock/wiremock:3.9.1`, `docker-compose.yml` del repo (`./stub` montado en solo lectura).

## Levantar

```bash
docker compose up -d
```

```
 Network perf-arquetipo_default Created
 Container perf-arquetipo-stub-1 Created
 Container perf-arquetipo-stub-1 Started
```

```
NAME                    IMAGE                     STATUS                   PORTS
perf-arquetipo-stub-1   wiremock/wiremock:3.9.1   Up 3 seconds (healthy)   0.0.0.0:8089->8080/tcp, [::]:8089->8080/tcp
```

## Los mappings con validación, dentro del contenedor

| Petición | HTTP |
|---|---|
| `POST /api/login` con `usuario01` / `clave-ficticia-01` | 200 |
| `POST /api/login` con par cruzado `usuario01` / `clave-ficticia-02` | 401 |
| `POST /api/login` con literales `${USER}` / `${PASS}` sin resolver | 401 |
| `POST /api/cart` con token y `SKU-1003` | 200 |
| `POST /api/cart` con token y `SKU-9999` | 400 |
| `POST /api/cart` sin token | 401 |
| `GET /api/orders` sin token | 401 |
| `GET /api/orders` con `Authorization: Bearer abc` | 200 |

## Flujo contra el contenedor (sin `-Pstub`)

```bash
mvn clean test -Dtest=CheckoutFlowTest -Dusers=3 -Dramp.seconds=1 -Dhold.seconds=8
```

```
[perf] env=local profile=load base.url=http://localhost:8089 users=3 ramp=1s hold=8s think=500ms sla.p95=1000ms sla.error=1.0% data=data/users.csv
[perf] muestras=76 errores=0 p95=12 ms media=8 ms duración=9 s
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Sin `-Pstub` no aparece la línea `[stub]`: el listener embebido no se registra.

## Reparto del CSV leído desde el journal de WireMock en Docker

```bash
mvn clean test -Dgroups=verificacion
```

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in com.equipo.perf.verificacion.CsvDistributionTest
[INFO] BUILD SUCCESS
```

Confirma que `CsvDistributionTest` funciona también contra el stub de Docker (usa `/__admin/requests`), no solo contra el embebido.

## Conflicto entre modalidades

Con el contenedor arriba, `mvn clean test -Pstub -Dtest=ReportsTest` falla con el mensaje esperado:

```
IllegalStateException: No se pudo iniciar el stub embebido en el puerto 8089. Si docker compose está arriba, bájalo (docker compose down): se usa una modalidad u otra.
```

## Bajar y restaurar

```bash
docker compose down        # contenedor y red eliminados
```

Docker Desktop estaba apagado y cerrado antes de la prueba; se cerró al terminar (`osascript -e 'tell application "Docker Desktop" to quit'`). Quedó sin contenedores de este proyecto y con el puerto 8089 libre. La imagen `wiremock/wiremock:3.9.1` sigue descargada en la caché local de Docker.

> En una prueba anterior el cierre se intentó con un nombre de aplicación incorrecto (`Docker`) y no se cerró: Docker Desktop siguió corriendo y el daemon quedó sin responder hasta que se cerró con el nombre correcto (`Docker Desktop`). Si un `docker` no responde, ciérralo y ábrelo de nuevo.
