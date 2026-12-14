# 0000. Registrar las decisiones de arquitectura mediante ADR

## Estado

Aceptado para el ejercicio.

## Contexto

Banca Empresarial Conectada permite que las empresas clientes del Banco Internacional consulten sus cuentas, inicien pagos y reciban avisos desde ContaNube. La solución servirá de base para conectar a otros aliados. Los trenes necesitan entender por qué se eligió cada alternativa y qué condiciones siguen pendientes para el piloto. [Documento del caso](../Caso%20Practico%20Marcelo%20Olalla.docx) · [Repositorio del proyecto](https://github.com/angelmolalla/bank-integration-archetype)

### Alternativas consideradas

- **Registrar las decisiones en el documento principal.** Concentra el análisis y obliga a recorrer varias secciones para reconstruir el motivo de un cambio.
- **Registrar una decisión por archivo.** Da a cada decisión un enlace y un historial propios. Permite relacionarla con los diagramas, el contrato y la implementación que se ven afectados.

## Decisión

Usamos un ADR por decisión relevante en `Anexos Cuarto Entregable/NNNN-titulo.md`. Cada archivo tiene un número consecutivo de cuatro dígitos y cuatro secciones en español. **Estado** indica el alcance y las validaciones pendientes. **Contexto** describe el problema y las alternativas. **Decisión** explica qué elegimos y por qué. **Consecuencias** recoge los beneficios, los compromisos y el trabajo pendiente. [Plantilla de Michael Nygard](https://github.com/architecture-decision-record/architecture-decision-record/blob/main/architecture-decision-record.github.io/src/content/templates/decision-record-template-by-michael-nygard.md)

### Decisiones del proyecto

- [0001. Acceso delegado para los ERP aliados](0001-acceso-delegado-para-erp.md)
- [0002. Consultas de saldos y movimientos desde vistas de lectura](0002-consultas-desacopladas-del-core.md)
- [0003. Aprobación de pagos con DocuSign](0003-aprobacion-de-pagos-con-docusign.md)
- [0004. Ejecución diferida durante el cierre nocturno](0004-ejecucion-diferida-durante-cierre.md)
- [0005. Seguimiento de pagos con resultado incierto](0005-seguimiento-de-pagos-con-timeout.md)
- [0006. Avisos de acreditación por evento](0006-avisos-de-acreditacion-por-evento.md)
- [0007. Arquetipo en Java con Spring Boot](0007-arquetipo-spring-boot-para-integraciones.md)

## Consecuencias

- Cada tren puede consultar el motivo de una decisión y comprobar cómo se refleja en el diseño o en el arquetipo.
- Cuando una decisión aceptada cambie, el tren crea un ADR nuevo, enlaza ambos registros y actualiza el estado del anterior. Así queda visible qué cambió y por qué.
- El índice se actualiza al incorporar nuevas decisiones. Los ADR enlazan los artefactos afectados, como el [contrato de pagos](../Anexos%20Quinto%20Entregable/Sincrono/openapi-pagos.yaml) o el [README del arquetipo](../Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md).
