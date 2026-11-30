# Requisitos: arquetipo de pruebas de performance

## Objetivo
Proyecto Maven reutilizable (Java 17, JUnit 5, jmeter-java-dsl 2.3, paquete `com.equipo.perf`) para que varios equipos escriban pruebas de performance cambiando solo configuración y agregando clases pequeñas.

## B1 · Configuración por ambiente sin tocar código
- B1.1 Archivos `src/test/resources/env/{default,local,qa,stg}.properties`.
- B1.2 Precedencia: `-Dclave` > `env/<env>.properties` > `env/default.properties`. Ambiente por defecto: `local`.
- B1.3 Claves obligatorias: base.url, users, ramp.seconds, hold.seconds, think.time.ms, sla.p95.ms, sla.error.pct, data.file, profile. `default.properties` define `profile=load`.
- B1.4 Falta de clave, archivo de ambiente o archivo de datos: falla antes de la carga, con mensaje que nombra la clave o ruta y el ambiente. Perfil desconocido: error que lista los válidos.
- B1.5 Perfiles (`-Dprofile`) aplicados sobre la configuración resuelta: smoke (users=1, ramp=1, hold=30), load (sin cambio), stress (users×3; ramp y hold sin cambio).
- B1.6 Un valor explícito por `-Dusers`, `-Dramp.seconds`, `-Dhold.seconds` se usa tal cual con cualquier perfil. Stress ×3 solo aplica a valores del archivo. Cubierto por test unitario.

## B2 · Estructura y capa reutilizable
- B2.1 `core/` sin negocio (sin URLs, endpoints ni payloads): `config/EnvConfig`, `config/LoadProfile`, `BaseFlowTest`, `Reports`, `Feeders`.
- B2.2 `api/`: un método = una petición (`AuthApi`, `CartApi`, `CheckoutApi`, `OrdersApi`), cada una con al menos una validación. Login extrae `TOKEN` con `jsonExtractor` y valida 200.
- B2.3 `flows/`: `support/AuthenticatedFlowTest` (abstracta, `prelude()` = `AuthApi.login()`), `CheckoutFlowTest` (< 15 líneas), `OrderHistoryFlowTest` (reutiliza `AuthApi`).
- B2.4 `BaseFlowTest.run(steps...)` arma el plan, ejecuta, registra resumen y llama `assertSla(stats)`. `prelude()` vacío por defecto.
- B2.5 Think time entre pasos, no después del último.
- B2.6 SLA sobre `stats.overall()`: falla si p95 > `sla.p95.ms` o % error > `sla.error.pct`; el mensaje muestra medido y umbral.
- B2.7 Reportes en `target/reports/<Flujo>/<yyyyMMdd-HHmmss>/` (HTML y JTL).
- B2.8 Flujos con `@Tag("perf")`; tests unitarios de core sin etiqueta.
- B2.9 Sin "..." ni TODOs en clases de core.

## Stub
WireMock en puerto 8089: `POST /api/login` (token), `POST /api/cart`, `POST /api/checkout`, `GET /api/orders` (los tres últimos exigen `Authorization: Bearer ...`). Dos modalidades con los mismos mappings en `stub/mappings/`: `docker compose up -d` y `mvn test -Pstub` (embebido, `LauncherSessionListener`, solo en ese perfil). No se usan a la vez.

## Ambientes
local = http://localhost:8089 (2 usuarios, hold 30 s); qa = https://qa.example.com; stg = https://stg.example.com (5 usuarios; stress → 15).

## Criterios de aceptación
- `mvn clean test -Pstub` corre el flujo y genera HTML.
- Cambiar URL, usuarios, duración y perfil no requiere editar Java.
- Existen los 4 `.properties`.
- `CheckoutFlowTest` < 15 líneas; `OrderHistoryFlowTest` reutiliza `AuthApi`.
- README v0, Nota 001 y ficha v0.5 en el repo.
- Sin credenciales reales.
- Toda dependencia nueva se justifica en la Nota 001.
