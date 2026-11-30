# Evidencia

| Archivo | Comando |
|---|---|
| [01-qa-load-url-override.md](01-qa-load-url-override.md) | `mvn test -Pstub -Denv=qa -Dbase.url=http://localhost:8089` |
| [02-stg-stress.md](02-stg-stress.md) | `mvn test -Pstub -Denv=stg -Dprofile=stress -Dbase.url=http://localhost:8089` |
| [03-qa-users-hold-explicitos.md](03-qa-users-hold-explicitos.md) | `mvn test -Pstub -Denv=qa -Dusers=5 -Dhold.seconds=60 -Dbase.url=http://localhost:8089` |
| [04-csv-llega-al-stub.md](04-csv-llega-al-stub.md) | Stub valida cuerpo de login y SKU; corrida positiva y control negativo |
| [05-asercion-fallida.md](05-asercion-fallida.md) | `mvn test -Pstub -Dtest=AssertionFailureFlowTest` |
| [06-clean-test-stub-final.md](06-clean-test-stub-final.md) | `mvn clean test -Pstub` con el código final |
| [07-docker-compose.md](07-docker-compose.md) | `docker compose up -d` y flujo contra el contenedor |
| [08-reparto-csv.md](08-reparto-csv.md) | `mvn clean test -Pstub -Dtest=CsvDistributionTest` |
| [09-login-por-iteracion.md](09-login-por-iteracion.md) | Experimento: login por iteración frente a una vez por hilo |
| [10-exportacion-jmx.md](10-exportacion-jmx.md) | `-Djmx.export=true`: el JMX se genera y se ejecuta en JMeter 5.6.3 |

Las corridas 01 a 06, 08 y 09 se hicieron contra el **stub WireMock embebido**; la 07, contra el stub en Docker. Las métricas no son línea base de ningún sistema real.

Entorno: macOS, JDK Temurin 21.0.11 compilando con `--release 17`, Maven 3.9.9, jmeter-java-dsl 2.3, WireMock 3.9.1.

Todas las corridas usan el stub con validación de cuerpo. La suite completa tiene 56 tests (46 unitarios, 3 flujos y 7 de verificación).

Las evidencias **06, 08 y 10** se hicieron con `data/users.csv` de **20 filas**. Las evidencias 01 a 03, 04, 07 y 09 se tomaron con el CSV anterior de **5 filas** y sus mappings; lo que muestran (resolución de configuración, validación de cuerpo, Docker, login por iteración) no depende del tamaño del CSV, y por eso no se repitieron. Las 01 a 03 conservan `Tests run: 37` de aquella suite.
