# andes-telemetry-sync

Motor *offline-first* en Java 21 + Spring Boot 3.4 para sincronización, parsing y validación geodésica de trazas GPX/FIT.

## Arquitectura
El proyecto implementa **Arquitectura Hexagonal (Ports & Adapters)**:
- `domain`: Modelos inmutables y lógica geodésica pura (cero dependencias de frameworks).
- `application`: Casos de uso y orquestación.
- `infrastructure`: Adaptadores de entrada (CLI/REST/Parsers) y salida (persistencia en memoria / SQLite).

## Requisitos
- JDK 21+
- Maven 3.9+

## Ejecución de pruebas (WSL2 / Linux)
```bash
mvn clean test
```