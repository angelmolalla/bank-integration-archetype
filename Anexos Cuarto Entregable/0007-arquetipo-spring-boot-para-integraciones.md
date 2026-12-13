# 0007. Arquetipo de integración en Java con Spring Boot

## Estado

Aceptado para el ejercicio.

## Contexto

El Banco necesita una base que un tren pueda reutilizar al crear otra API. El caso pide implementar la iniciación de un pago contra un simulador del Core, incluida la pérdida de respuesta después del débito. El equipo del piloto cuenta con tres personas y tres meses. [Enunciado, secciones 4, 6 y 7](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf)

### Alternativas consideradas

- **Java con Spring Boot.** Es la tecnología elegida para el ejercicio y coincide con la que usan los contenedores propuestos en el C2.
- **Java con Quarkus.** También está contemplado en el enunciado. Para este ejercicio implicaría mantener una base distinta de la que ya se seleccionó para la solución.
- **Conectar la API directamente al cliente SOAP.** Reduce el trabajo inicial del ejemplo. Liga el comportamiento de la API al Core y dificulta reutilizar la plantilla con otro sistema.

## Decisión

El arquetipo será un proyecto ejecutable en Java con Spring Boot. Separará el contrato de la API, el dominio de la orden de pago y el adaptador al Core legado. Incluirá un simulador de `WS_Transferencia`, errores uniformes, un identificador de correlación y registros sin datos sensibles. El README explicará cómo ejecutarlo y cómo usarlo para crear otra API. [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio) · [ADR 0005](0005-seguimiento-de-pagos-con-timeout.md)

## Consecuencias

- El equipo podrá cambiar el adaptador o el simulador manteniendo las reglas de pago y el contrato separados.
- Las pruebas automatizadas cubrirán un pago confirmado, una solicitud repetida y un timeout después de que el simulador haya registrado el débito.
- Para reproducir el flujo localmente, el arquetipo usará simuladores donde corresponda. El alta del aliado, la firma y la conexión con el Core real se validarán como parte del piloto.
