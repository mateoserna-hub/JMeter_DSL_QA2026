---
inclusion: always
---
# Un flujo nuevo
Un flujo nuevo = una clase en `flows/` + métodos en `api/` solo si la petición no existe.
1. Buscar en `api/` si la petición ya existe y reutilizarla.
2. Si no existe, agregar un método (una petición, al menos una validación) en la clase `api/` de su dominio.
3. Crear `<Nombre>FlowTest` extendiendo `BaseFlowTest` (o `AuthenticatedFlowTest` si requiere login), con `@Tag("perf")`, que llame `run(...)` con los pasos.
4. No duplicar login, URLs ni configuración en el flujo. Los valores salen de `env/*.properties`.
