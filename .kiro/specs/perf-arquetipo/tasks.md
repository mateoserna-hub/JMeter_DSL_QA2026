# Tareas
- [x] 1. Steering files
- [x] 2. pom.xml y .gitignore; `mvn -q compile`
- [x] 3. Test descartable de firmas API 2.3 y propagación de `-D` por Surefire
- [x] 4. EnvConfig, LoadProfile, 4 .properties y tests unitarios
- [x] 5. Feeders, Reports, BaseFlowTest con SLA
- [x] 6. Stub: mappings, docker-compose, perfil -Pstub
- [x] 7. api/ y data/users.csv
- [x] 8. AuthenticatedFlowTest, CheckoutFlowTest, OrderHistoryFlowTest; `mvn clean test -Pstub`
- [x] 9. Evidencia B1 en docs/evidence/
- [x] 10. README, Nota 001, ficha v0.5, plantilla de PR
- [x] 11. Revisión de criterios de aceptación

## Notas de ejecución
- Hallazgo: `jsonExtractor` usa JMESPath por defecto en DSL 2.3; se fuerza `JSON_PATH`.
- Cerrado en la segunda iteración: stub con validación de cuerpo, aserción fallida, corrida final, Docker, git.
