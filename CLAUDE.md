# CLAUDE.md: booking-service

Las reglas de negocio, historias, arquitectura y convenciones de todo el sistema están en el repo hermano `project-docs`: lee su `CLAUDE.md` primero y trabaja una historia por rama y PR (flujo y definición de hecho allí).

Lo propio de este repo:
- El no solapamiento lo garantiza **la base de datos** (restricción de exclusión `tstzrange` + `btree_gist`, ADR-0004); el código solo traduce la violación a 409. No lo reemplaces por una comprobación en código.
- Precio: reglas puras sin Spring en `pricing` (patrón Strategy), dinero `long` en COP, un único redondeo `HALF_UP` al final (RN-PRC-04). La zona horaria del espacio decide hora pico y fin de semana.
- Nada depende del reloj real: se inyecta `Clock`. Los instantes son `Instant` UTC.
- Identidad: solo se confía en `X-User-Id`, `X-User-Role` y `X-User-Email` del gateway; rol y propiedad se comprueban en el servicio (reserva ajena: 404).
- Cada cambio de estado a CONFIRMED, CANCELLED o EXPIRED guarda su evento en la tabla `outbox` en la **misma transacción** (ADR-0003).
- `mvn test` para pruebas; `mvn verify` en CI (Testcontainers necesita Docker).
