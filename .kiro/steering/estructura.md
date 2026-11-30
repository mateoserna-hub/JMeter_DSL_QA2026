---
inclusion: always
---
# Estructura del arquetipo
- Paquete base `com.equipo.perf` bajo `src/test/java`.
- `core/`: infraestructura sin negocio (`config/EnvConfig`, `config/LoadProfile`, `BaseFlowTest`, `Reports`, `Feeders`).
- `api/`: una clase por dominio (`AuthApi`, `CartApi`, `CheckoutApi`, `OrdersApi`); un método = una petición.
- `flows/`: una clase por flujo. `flows/support/` guarda plantillas intermedias (`AuthenticatedFlowTest`).
- Configuración en `src/test/resources/env/{default,local,qa,stg}.properties`; datos en `data/`; stub en `stub/mappings/`.
- Documentación en español: `README.md`, `docs/decisions/`, `docs/research/`, `docs/evidence/`.
- Documentación y mensajes de error en español.
