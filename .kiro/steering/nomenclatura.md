---
inclusion: always
---
# Nomenclatura
- Flujos: `<Nombre>FlowTest` en `flows/`, con `@Tag("perf")`.
- APIs: `<Dominio>Api` en `api/`, métodos estáticos con verbo (`login`, `addToCart`, `checkout`, `listOrders`).
- Tests unitarios de core: `<Clase>Test`, sin etiqueta.
- Claves de propiedades: minúsculas con puntos (`base.url`, `sla.p95.ms`).
- Reportes: `target/reports/<Flujo>/<yyyyMMdd-HHmmss>/`.
