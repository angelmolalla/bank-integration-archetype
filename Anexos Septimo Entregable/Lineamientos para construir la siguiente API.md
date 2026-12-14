# Lineamientos para construir la siguiente API

**Banco Internacional · Banca Empresarial Conectada**

## 1. Delimita la capacidad antes de programar

Parte del AS IS para identificar qué paso manual se elimina, como la carga de archivos de pago. En el TO BE define el actor, la capacidad, el resultado esperado y quién responde cuando falla. Relaciona la operación con el dominio BIAN 14.0.0 que corresponda y señala el sistema responsable y sus dependencias en el C4. Por ejemplo, el J3 usa `PaymentOrderInitiation` para iniciar y seguir un pago, mientras el Core ejecuta el débito. Registra en un ADR los cambios que afecten a otros trenes o a los aliados. [Documento final](../Caso%20Practico%20Marcelo%20Olalla.docx) · [Flujos](../Anexos%20Tercer%20Entregable/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [C4](../Anexos%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio)

## 2. Reutiliza el arquetipo y publica el contrato primero

Copia el proyecto base con Java 21, Spring Boot y Gradle. Cambia el nombre del artefacto y el paquete según el C4. Conserva `controller` y `dto` para la entrada, `service` y `domain` para coordinar y aplicar las reglas, `dao` para persistir y `adapter` para las dependencias externas. Normaliza formatos y códigos SOAP en el adaptador.

Define OpenAPI 3.x para REST y AsyncAPI para eventos. Usa los contratos del entregable 5 como referencia para versionado, permisos, ejemplos y errores. Publica en Swagger el mismo YAML del repositorio. Si un cambio rompe a un consumidor, planifica una versión nueva y acuerda la migración con los aliados. [Contratos](../Anexos%20Quinto%20Entregable/) · [Arquetipo](../Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md)

## 3. Protege el acceso y deja trazabilidad

Para J1, autentica al cliente en el Banco con OpenID Connect y delega el acceso con OAuth 2.0 mediante código de autorización con PKCE. Azure API Management valida el token de corta duración y limita el tráfico por aliado. Antes de cada acceso o entrega, verifica aliado, empresa, cuenta, operación y consentimiento vigente. Aplica la revocación a nuevas solicitudes y avisos y conserva el seguimiento interno de pagos ya enviados.

Devuelve errores con `application/problem+json`, código estable y `X-Correlation-Id`. Registra estado, operación y correlación con identificadores opacos. Mantén credenciales, tokens, datos personales y cuerpos sensibles fuera de los registros. [ADR 0001](../Anexos%20Cuarto%20Entregable/0001-acceso-delegado-para-erp.md)

## 4. Trata cada operación según su efecto en el Core

- **J2. Consultas.** Sirve saldos y movimientos desde vistas de lectura. Informa cuándo se calculó el saldo disponible y pagina movimientos por cursor con un identificador estable. Devuelve `503` si el saldo supera la antigüedad acordada. Valida con Core si las lecturas cuentan dentro de las 50 TPS compartidas.
- **J3. Pagos.** Aplica la matriz de firmas del Banco. Sobre USD 10.000, creador y aprobador deben ser distintos. Vincula la aprobación a la versión de la orden. Usa `Idempotency-Key` por aliado y empresa y guarda el intento antes de invocar el Core. Una repetición idéntica devuelve el mismo `paymentId`. Si la misma clave trae otros datos, responde `409`. Ante timeout ambiguo o código 99, deja `EN_VERIFICACION` y permite consultarlo sin reenviar el débito. Publica el resultado final con evidencia. En el cierre de 23:00 a 01:30, difiere solo con aprobación de Negocio. Si el diferimiento está deshabilitado, responde `503` con `Retry-After` para una orden nueva lista para enviar.
- **J4. Avisos.** Envía webhooks HTTPS firmados para acreditaciones confirmadas y suscripciones vigentes. Conserva el `eventId` al reintentar. El ERP deduplica y confirma después de guardar el aviso. Ofrece recuperación de avisos faltantes. [ADR 0002–0006](../Anexos%20Cuarto%20Entregable/)

## 5. Verifica antes de entregar

Mantén la configuración en `application.properties` con variables por ambiente y credenciales en Secrets de Kubernetes. Sustituye los simuladores antes de habilitar producción y documenta la ejecución en el README. Prueba el contrato, la autorización y los fallos de las dependencias. Para pagos, simula la pérdida de respuesta después del débito, repite la solicitud en paralelo y comprueba que hubo un solo débito y que el estado sigue consultable. Ejecuta `gradlew check bootJar` y exige al menos **80 % de cobertura de líneas** con JaCoCo. [Enunciado, secciones 6 y 7](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [ADR 0007](../Anexos%20Cuarto%20Entregable/0007-arquetipo-spring-boot-para-integraciones.md)
