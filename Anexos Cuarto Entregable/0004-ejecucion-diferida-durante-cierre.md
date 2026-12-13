# 0004. Ejecución diferida de pagos durante el cierre nocturno

## Estado

Propuesto. Banca Pymes y Operaciones deben confirmar que el piloto acepta pagos diferidos.

## Contexto

El Core deja de aceptar transacciones monetarias entre las 23:00 y la 01:30, según la hora del Banco. Una orden puede completar sus firmas en ese intervalo. ContaNube necesita saber si el pago sigue pendiente y cuándo podría ejecutarse. [Enunciado, secciones 3 y 4](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, supuestos y preguntas para negocio](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Rechazar las órdenes aprobadas durante el cierre.** Simplifica la operación del Banco. La empresa tendría que volver a solicitar su envío después de la reapertura.
- **Aceptar la orden y programar su ejecución.** Conserva el pago y sus aprobaciones. Requiere una espera persistente, estados consultables y reglas de cancelación.

## Decisión

Si el negocio acepta el diferimiento, el Sistema de Pagos recibirá las órdenes aprobadas por `payments.execution`. Durante el cierre guardará en una sola transacción el estado **En espera de ventana** y la tarea en la tabla SQL Server `payment_execution_queue`. La tarea conserva el `paymentId` y la primera hora habilitada. Al reabrir, el sistema recuperará las órdenes, revalidará permisos y firmas y las despachará según la cuota del Core. El adaptador comprobará la ventana justo antes de llamar a `WS_Transferencia`. [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio) · [Anexo de tópicos y cola de espera](../Anexo%20Tercer%20Entregable/Anexo%20Lista%20de%20topicos.docx)

## Consecuencias

- ContaNube conserva el `paymentId` y puede consultar la espera. La hora habilitada indica cuándo puede comenzar el despacho, que depende de la disponibilidad y la capacidad del Core.
- El equipo debe acordar qué órdenes pueden diferirse, el plazo esperado de atención y hasta qué momento puede cancelarlas el cliente.
- La reapertura habilita el primer envío de las órdenes pendientes. Un pago enviado con resultado incierto sigue el [ADR 0005](0005-seguimiento-de-pagos-con-timeout.md).
