# booking-service

Reservas de espacios, precios, pagos simulados y publicación fiable de eventos del sistema de reservas. Garantiza en la base de datos que dos reservas activas no se solapen (restricción de exclusión de PostgreSQL) y publica `BookingConfirmed`, `BookingCancelled` y `BookingExpired` con el patrón outbox.

- Stack: Java 17, Spring Boot 3.3, PostgreSQL (Flyway), Resilience4j, RabbitMQ, springdoc-openapi.
- Documentación, historias y reglas de negocio: [project-docs](https://github.com/Microservices-Space-registration/project-docs) (reglas `RN-BKG-*` y `RN-PRC-*`, [ADR-0003](https://github.com/Microservices-Space-registration/project-docs/blob/main/docs/adr/0003-mensajeria-y-outbox.md) y [ADR-0004](https://github.com/Microservices-Space-registration/project-docs/blob/main/docs/adr/0004-no-solapamiento-en-bd.md)).
- Historias: [issues US-BKG-01 a 09](https://github.com/Microservices-Space-registration/booking-service/issues).
- Puerto interno 8083. Solo el gateway lo alcanza (`/api/bookings/**`); `/internal/**` y `/actuator/**` no salen de la red de Docker.
